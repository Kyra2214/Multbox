package com.kyra2214.multbox.platform.processes

import android.app.ActivityManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import com.kyra2214.multbox.core.isolation.IsolatedSnapshotValidator
import com.kyra2214.multbox.core.isolation.SharedPreferencesWorkerSlotStore
import com.kyra2214.multbox.core.isolation.WorkerProcessSlot
import com.kyra2214.multbox.core.isolation.WorkerSlotAllocator
import com.kyra2214.multbox.core.context.ContextVersionManager
import com.kyra2214.multbox.core.context.ProjectMemoryManager
import com.kyra2214.multbox.core.session.SessionManager
import com.kyra2214.multbox.data.repository.RoomContextRepository
import com.kyra2214.multbox.data.repository.RoomProjectMemoryRepository
import kotlinx.coroutines.launch
import com.kyra2214.multbox.data.database.DatabaseProvider
import com.kyra2214.multbox.data.repository.RoomSessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

internal object IsolatedSessionProtocol {
    const val DESCRIPTOR = "com.kyra2214.multbox.platform.processes.IsolatedSessionIpc"
    const val TRANSACTION_SAVE_SNAPSHOT = IBinder.FIRST_CALL_TRANSACTION
    const val TRANSACTION_SAVE_CONTEXT = IBinder.FIRST_CALL_TRANSACTION + 1
    const val TRANSACTION_LIST_BOXES = IBinder.FIRST_CALL_TRANSACTION + 2
    const val TRANSACTION_SWITCH_BOX = IBinder.FIRST_CALL_TRANSACTION + 3
}

/**
 * Receives snapshot updates from isolated worker processes and persists them in the main process
 * database. The service is not exported (same-app callers only). The caller's pid is mapped to its
 * worker slot, which must be the slot bound to the Box in the payload; anything else is dropped.
 */
class IsolatedSessionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var sessionManager: SessionManager
    private lateinit var contextVersionManager: ContextVersionManager
    private lateinit var projectMemoryManager: ProjectMemoryManager

    override fun onCreate() {
        super.onCreate()
        val database = DatabaseProvider.get(applicationContext)
        sessionManager = SessionManager(
            RoomSessionRepository(database.sessionDao(), database.appStateDao()),
            scope
        )
        contextVersionManager = ContextVersionManager(RoomContextRepository(database.contextDocumentDao()))
        projectMemoryManager = ProjectMemoryManager(RoomProjectMemoryRepository(database.projectMemoryDao()))
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code == IsolatedSessionProtocol.TRANSACTION_LIST_BOXES) {
                data.enforceInterface(IsolatedSessionProtocol.DESCRIPTOR)
                val currentBoxId = data.readString()
                val boxes = listBoxesForCaller(Binder.getCallingPid(), currentBoxId).orEmpty()
                reply?.writeNoException()
                reply?.writeInt(boxes.size)
                boxes.forEach { box ->
                    reply?.writeString(box.id)
                    reply?.writeString(box.displayName)
                    reply?.writeString(box.providerKey)
                }
                return true
            }
            if (code == IsolatedSessionProtocol.TRANSACTION_SWITCH_BOX) {
                data.enforceInterface(IsolatedSessionProtocol.DESCRIPTOR)
                val currentBoxId = data.readString()
                val targetBoxId = data.readString()
                val thirdPartyCookiesEnabled = data.readInt() != 0
                val launched = switchBoxForCaller(
                    Binder.getCallingPid(), currentBoxId, targetBoxId, thirdPartyCookiesEnabled
                )
                reply?.writeNoException()
                reply?.writeInt(if (launched) 1 else 0)
                return true
            }
            if (code == IsolatedSessionProtocol.TRANSACTION_SAVE_CONTEXT) {
                data.enforceInterface(IsolatedSessionProtocol.DESCRIPTOR)
                handleSaveContext(
                    pid = Binder.getCallingPid(),
                    boxId = data.readString(),
                    providerKey = data.readString(),
                    projectName = data.readString(),
                    title = data.readString(),
                    sourceUrl = data.readString(),
                    markdown = data.readString()
                )
                return true
            }
            if (code != IsolatedSessionProtocol.TRANSACTION_SAVE_SNAPSHOT) {
                return super.onTransact(code, data, reply, flags)
            }
            data.enforceInterface(IsolatedSessionProtocol.DESCRIPTOR)
            val boxId = data.readString()
            val url = data.readString()
            val title = data.readString()
            val scrollX = data.readInt()
            val scrollY = data.readInt()
            handleSave(Binder.getCallingPid(), boxId, url, title, scrollX, scrollY)
            return true
        }
    }

    private fun listBoxesForCaller(pid: Int, currentBoxId: String?): List<com.kyra2214.multbox.data.database.entity.BoxEntity>? {
        if (currentBoxId.isNullOrBlank()) return null
        val sender = callerSlot(pid) ?: return null
        val allocator = WorkerSlotAllocator(SharedPreferencesWorkerSlotStore(applicationContext))
        if (allocator.slotOf(currentBoxId) != sender) return null
        return DatabaseProvider.get(applicationContext).boxDao().findAllForWorkerIpc()
    }

    private fun switchBoxForCaller(
        pid: Int, currentBoxId: String?, targetBoxId: String?, thirdPartyCookiesEnabled: Boolean
    ): Boolean {
        if (currentBoxId.isNullOrBlank() || targetBoxId.isNullOrBlank() || currentBoxId == targetBoxId) return false
        val sender = callerSlot(pid) ?: return false
        val database = DatabaseProvider.get(applicationContext)
        val allocator = WorkerSlotAllocator(SharedPreferencesWorkerSlotStore(applicationContext))
        if (allocator.slotOf(currentBoxId) != sender) return false
        val target = database.boxDao().findByIdForWorkerIpc(targetBoxId) ?: return false
        val slot = when (val allocation = runCatching { allocator.allocate(target.id) }.getOrNull()) {
            is com.kyra2214.multbox.core.isolation.SlotAllocation.Assigned -> allocation.slot
            else -> return false
        }
        val snapshot = database.sessionDao().findByBoxIdForWorkerIpc(target.id)
        val url = snapshot?.lastUrl?.takeIf(IsolatedBoxActivity::isSafeHttpsUrl)
            ?: target.startUrl?.takeIf(IsolatedBoxActivity::isSafeHttpsUrl)
            ?: return false
        return runCatching {
            startActivity(
                Intent(applicationContext, IsolatedBoxLauncher.activityClass(slot))
                    .putExtra(IsolatedBoxActivity.EXTRA_BOX_ID, target.id)
                    .putExtra(IsolatedBoxActivity.EXTRA_URL, url)
                    .putExtra(IsolatedBoxActivity.EXTRA_PROVIDER_KEY, target.providerKey)
                    .putExtra(IsolatedBoxActivity.EXTRA_BOX_NAME, target.displayName)
                    .putExtra(IsolatedBoxActivity.EXTRA_SCROLL_X, snapshot?.scrollX ?: 0)
                    .putExtra(IsolatedBoxActivity.EXTRA_SCROLL_Y, snapshot?.scrollY ?: 0)
                    .putExtra(IsolatedBoxActivity.EXTRA_THIRD_PARTY_COOKIES, thirdPartyCookiesEnabled)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }

    private fun callerSlot(pid: Int): WorkerProcessSlot? {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val processName = manager.runningAppProcesses.orEmpty().firstOrNull { it.pid == pid }?.processName
        return WorkerProcessSlot.fromProcessName(processName, packageName)
    }

    private fun handleSaveContext(
        pid: Int, boxId: String?, providerKey: String?, projectName: String?,
        title: String?, sourceUrl: String?, markdown: String?
    ) {
        val allocator = WorkerSlotAllocator(SharedPreferencesWorkerSlotStore(applicationContext))
        val payload = IsolatedSnapshotValidator.validateContext(
            senderSlot = callerSlot(pid),
            boundSlot = boxId?.let(allocator::slotOf),
            boxId = boxId, providerKey = providerKey, projectName = projectName,
            title = title, sourceUrl = sourceUrl, markdown = markdown
        ) ?: return
        scope.launch {
            // Same persistence steps as the main-process import: version, then reference index.
            runCatching {
                contextVersionManager.saveImported(
                    payload.boxId, payload.providerKey, payload.projectName,
                    payload.title, payload.sourceUrl, payload.markdown
                )
                projectMemoryManager.addReferences(payload.projectName, payload.markdown)
            }
        }
    }

    private fun handleSave(pid: Int, boxId: String?, url: String?, title: String?, scrollX: Int, scrollY: Int) {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val processName = manager.runningAppProcesses.orEmpty().firstOrNull { it.pid == pid }?.processName
        // The allocator state is re-read from disk because workers are bound by the main process
        // and the cached state may be stale relative to another instance.
        val freshAllocator = WorkerSlotAllocator(SharedPreferencesWorkerSlotStore(applicationContext))
        val snapshot = IsolatedSnapshotValidator.validate(
            senderSlot = WorkerProcessSlot.fromProcessName(processName, packageName),
            boundSlot = boxId?.let(freshAllocator::slotOf),
            boxId = boxId,
            url = url,
            title = title,
            scrollX = scrollX,
            scrollY = scrollY,
            nowEpochMillis = System.currentTimeMillis()
        ) ?: return
        sessionManager.scheduleSnapshotSave(snapshot)
    }
}

/** Worker-side client. One-way calls: the worker never blocks on the main process. */
class IsolatedSessionClient(private val context: Context) {
    @Volatile private var binder: IBinder? = null
    private var bound = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) { binder = service }
        override fun onServiceDisconnected(name: ComponentName) { binder = null }
    }

    fun bind() {
        if (bound) return
        bound = context.bindService(
            Intent(context, IsolatedSessionService::class.java),
            connection,
            Context.BIND_AUTO_CREATE
        )
    }

    /** Returns `false` when the main process is not connected yet; the caller may retry later. */
    fun listBoxes(currentBoxId: String): List<WorkerBoxOption>? {
        val target = binder ?: return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(IsolatedSessionProtocol.DESCRIPTOR)
            data.writeString(currentBoxId)
            if (!target.transact(IsolatedSessionProtocol.TRANSACTION_LIST_BOXES, data, reply, 0)) return null
            reply.readException()
            val count = reply.readInt().coerceIn(0, 100)
            List(count) {
                WorkerBoxOption(
                    id = reply.readString().orEmpty(),
                    name = reply.readString().orEmpty(),
                    providerKey = reply.readString().orEmpty()
                )
            }
        } catch (_: android.os.RemoteException) {
            null
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    fun switchToBox(currentBoxId: String, targetBoxId: String, thirdPartyCookiesEnabled: Boolean): Boolean {
        val target = binder ?: return false
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(IsolatedSessionProtocol.DESCRIPTOR)
            data.writeString(currentBoxId)
            data.writeString(targetBoxId)
            data.writeInt(if (thirdPartyCookiesEnabled) 1 else 0)
            if (!target.transact(IsolatedSessionProtocol.TRANSACTION_SWITCH_BOX, data, reply, 0)) return false
            reply.readException()
            reply.readInt() == 1
        } catch (_: android.os.RemoteException) {
            false
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    fun sendSnapshot(boxId: String, url: String?, title: String?, scrollX: Int, scrollY: Int): Boolean {
        val target = binder ?: return false
        if (url.isNullOrBlank()) return false
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(IsolatedSessionProtocol.DESCRIPTOR)
            data.writeString(boxId)
            data.writeString(url)
            data.writeString(title.orEmpty())
            data.writeInt(scrollX)
            data.writeInt(scrollY)
            target.transact(IsolatedSessionProtocol.TRANSACTION_SAVE_SNAPSHOT, data, null, IBinder.FLAG_ONEWAY)
            return true
        } catch (_: android.os.RemoteException) {
            return false
        } finally {
            data.recycle()
        }
    }

    /** `false` if not connected, the document is too large for Binder, or the call failed. */
    fun sendContext(
        boxId: String, providerKey: String, projectName: String,
        title: String, sourceUrl: String, markdown: String
    ): Boolean {
        val target = binder ?: return false
        if (markdown.length > IsolatedSnapshotValidator.MAX_CONTEXT_CHARS) return false
        val data = Parcel.obtain()
        return try {
            data.writeInterfaceToken(IsolatedSessionProtocol.DESCRIPTOR)
            data.writeString(boxId)
            data.writeString(providerKey)
            data.writeString(projectName)
            data.writeString(title)
            data.writeString(sourceUrl)
            data.writeString(markdown)
            target.transact(IsolatedSessionProtocol.TRANSACTION_SAVE_CONTEXT, data, null, IBinder.FLAG_ONEWAY)
            true
        } catch (_: android.os.RemoteException) {
            false
        } catch (_: android.os.TransactionTooLargeException) {
            false
        } finally {
            data.recycle()
        }
    }

    fun unbind() {
        if (bound) {
            try { context.unbindService(connection) } catch (_: IllegalArgumentException) { }
            bound = false
        }
        binder = null
    }
}

/** Minimal Box metadata exposed to a worker only after its current slot is authenticated. */
data class WorkerBoxOption(val id: String, val name: String, val providerKey: String)
