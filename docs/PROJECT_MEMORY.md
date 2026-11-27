# Project Memory

Project memory is stored locally and keyed by a normalized project name. It is separate from the navigation session and from the versioned Markdown context documents.

## Stored project profile

- Project name and objective
- Instructions and constraints
- Confirmed decisions
- Progress and pending tasks
- Problems and attempts
- Next task
- Uncertainties

The Context Metadata dialog loads the last saved profile for the active project and allows the user to revise it before generating a new context.

## References

Markdown links found in generated or imported context documents are indexed as project references. The References dialog lists, opens and removes those links. Duplicate URLs are ignored per project.

## Restore

When a Markdown context is imported and confirmed, the importer parses the known project sections and restores the project memory. Missing sections remain empty; the parser does not invent information.

## Persistence

Project memory and references use Room tables. Context history remains associated with Box and project name in the separate context_documents table. All records remain on-device.
