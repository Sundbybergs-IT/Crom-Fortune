# AGENTS.md

See [ARCHITECTURE.md](ARCHITECTURE.md) for the module structure, dependency direction,
data flow, UI conventions, and verification guidance.

## Code style
- Prefer small changes over large changes unless task is explicitly about restructuring
- Prefer Material components before customization
- Modifier parameters always first in function signatures
- Prefer named parameters for function calls, especially when passing multiple values of the same type or when argument meaning is not obvious

## User-facing text and localization
- Never hardcode user-visible text in Kotlin or Compose code.
- Add user-facing strings to the feature module's `res/values/strings.xml`.
- Add translations to every supported locale, including `values-sv/strings.xml`.
- Use `stringResource(...)` in Compose and `context.getString(...)` outside Compose.
- This includes labels, buttons, errors, dialogs, accessibility text, and empty states.
- Internal identifiers, enum values, log tags, and API payload fields may remain in code.
