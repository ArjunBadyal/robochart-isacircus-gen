# Release notes: controller layer (DRAFT, branch controller-layer, not released)

Draft started 29 Nov 2026. Controllers, operations and modules (docs/CONTROLLER_PLAN.md) are added here at the
preparation of the merge; the two items below were done on 29 Nov 2026.

## New: the model is checked before anything is generated

The IsaCircus menu command now checks the model first and generates nothing if the model has an error
(`ModelChecks`; details in `docs/RESERVED_NAMES.md`):

- RoboTool's own checks of every file read (the selected file, its package and the imported packages): syntax,
  linking (unresolved names) and the RoboChart validator, the checks that the RoboTool editor shows as markers.
  Before, a model with such errors was translated anyway (the plugin did not run the validator), with
  wrong or incomplete output, or the generation stopped far from the cause.
- The names of the model against the names reserved by the generator: the generator's own names (`share`,
  `terminate`, `aviol`, `gviol`, `SSTOP`, `assume`, `guar`, ...), names with `__` or with `_` at the beginning or
  the end, Isabelle keywords and HOL-CSP names as names of types, enumeration literals and functions (the names
  printed bare), and names that coincide with a generated channel. One list, `ReservedNames.java`.

With an error, a dialog lists the errors (file, line, message) and asks to fix them in RoboTool; the same lines go
to the console (Error Log) and `~/.isacircus/compile.log`. Warnings alone (e.g. RoboTool's "the whole condition is
ignored" for a timed condition) are logged and the generation goes on. A model that cannot be loaded (unresolved
references) now also gets its errors listed with their lines. dev-tools `GenAll` makes the same checks (exit code 3
for a refused model; option `nocheck` for development tests).

## Changed: timed constructs on every level

A transition condition with `since(C)` or `sinceEntry(S)` is ignored as a whole, with a GENERATOR WARNING; `wait`
and the clock reset `#C` are `Skip`; a statement with a deadline is its statement; transition deadlines and clock
resets are ignored. This is RoboTool's untimed CSP-M (docs/SEMANTICS_DIFFERENCES.md entry 36), now for state
machines, controllers and modules alike. Before, a state machine or controller with a timed condition stopped the
generation ("The 'no null' constraint is violated"), and `wait`, `#C` and deadline statements were left out
(GENERATOR_ERROR_missing_action); `sinceEntry` was not recognised at all. A deadlock-freedom result for such a model
is about the untimed abstraction, not about the timed model.

An expression that the generator does not translate (e.g. a set comprehension) is now the marker
`GENERATOR_ERROR_expression_<kind>` on every level (Isabelle stops there, with the kind in the name), instead of
stopping the generation; an untranslated precondition of a function still gives
`GENERATOR_ERROR_untranslated_precondition_<f>`.
