# Checks before generation and reserved names (29 Nov 2026)

Fang's point 3 (29 Nov 2026). Before anything is generated, the plugin's menu command and dev-tools `GenAll` run
`ModelChecks` (`circus.robocalc.robochart.epsilon.isacircus/src/.../loader/ModelChecks.java`). With an error,
nothing is generated; warnings are reported and the generation goes on.

## 1. RoboTool's own checks

Every file that RctLoader reads (the selected file, its package and the imported packages) is loaded again into one
resource set of the RoboChart language together with all other source files of the project (only for resolving
references, as the RoboTool editor resolves them against its index of the whole project; a file of the same package
may use a file outside the closure), the references are resolved, and each file read by RctLoader is validated by Xtext's
`IResourceValidator` with `CheckMode.ALL`: syntax errors, linking errors (unresolved names) and the RoboChart
validator (the well-formedness conditions; the checks that the RoboTool editor shows as markers). A model that
RctLoader cannot load at all (unresolved references) is checked as the selected file alone, so that its errors are
listed with their lines. An exception inside RoboTool's validator (Xtext reports it as the error "Error executing
EValidator"; seen on 29 Nov 2026 with `mm_enums`, a ClassCastException on an enumeration value) is not a finding
about the model: it is reported as a warning, and the other checks still apply.

## 2. Reserved names

The one list is `ReservedNames.java` (same package; the Isabelle outer keywords in `IsabelleKeywords.java`). The
generator prints most model names with a prefix or the FQN of their container (`get_x_<FQN>`, `NID_s_<FQN>`,
`e_<FQN>__in`, `Trans_<FQN>`, ...); only the names of types (enumerations, records, primitive and named types,
enumeration literals) and of functions are printed bare (`datatype Colour = "red" | ...`, `consts f :: ...`). A
model name is refused if:

1. it equals a name of the generator (`GENERATOR`): `share`, `terminate`, `terminate_channel`, `aviol`, `gviol`,
   `SSTOP`, `SSTOP_aux`, `assume`, `guar`, `chan_event`, `actions`, `trans_core_action`, `rn_a`, `rn_b`,
   `discrete_cpo`, `internal`, `enter`, `entered`, `exit`, `exited`, `interrupt`; for every kind of name
   (Fang, 29 Nov 2026), also where the generated output would not break (an event `terminate` gives the channels
   `terminate_in`, `terminate_out`);
2. it contains `__`, or begins or ends with `_` (the separators of generated names: `n__id`, `internal__`,
   `e_<FQN>__in`, `b__a`, `value__v`);
3. it is a bare name (type, literal, or a function defined in or called from the selected file: other functions
   of library files are not printed, e.g. the function `real` of the Turtlebot model's `sequence_functions.rct`,
   called only in a postcondition of another file) and
   - equals a name of HOL/HOL-CSP that the templates print (`HOL_CSP`: `Skip`, `STOP`, `SKIP`, `DF`, `True`,
     `False`, `UNIV`, `int`, `nat`, `bool`, `real`, `set`, `list`, `process`, `write`, `read`, ...), or
   - equals an Isabelle keyword of the theories' context: outer syntax (324 commands and minor keywords, e.g.
     `lemma`, `datatype`, `done`, `where`, `and`, `for`) or inner syntax (74 identifiers, e.g. `if`, `then`,
     `else`, `case`, `of`, `let`, `in`, `div`, `mod`, `o`, `O`, `SOME`, `THE`, `Skip`), or
   - begins with a prefix of the generated names (`PREFIXES`: `get_`, `set_`, `enter_`, `NID_`, `Trans_`,
     `Memory_`, `stm_op_`, `below_`, ...), or
   - is the name of an event followed by `_in` or `_out` (`go_in` with an event `go`: the channels of an event of
     a machine alone);
4. it is a variable, constant or parameter named `<p><v>`, with `p` one of `get_`, `set_`, `set_EXT_`, `setL_`,
   `setR_` and `v` another variable, constant or parameter: its bound name `<p><v>_<FQN>` would be the channel of
   `v` (a bound name equal to a channel is read as the channel, in Isabelle and in CSP-M).

Not refused: an Isabelle keyword as the name of an event, state, machine, controller, module, operation,
interface, variable, ...: these are never printed bare (an event `done` is `done_in`, `done_<FQN>__in`; a state
`lemma` is `NID_lemma_<FQN>`). The regression models use such names (event `done` in c5, operation reference `o` in
c7). Not refused either: an event `get_x` next to a variable `x` (the channels differ: `get_x_<FQN>` and
`get_x_<FQN>__in`; the DTI models have events `newModel` and `get_newModel`).

Rule 4 compares the names of the whole model, not per container, so it can refuse a pair that would not collide
(two different machines); renaming one of them is always enough.

## 3. Updating the lists

- `GENERATOR`, `HOL_CSP`, `PREFIXES`, `VAR_PREFIXES`, `SUFFIXES`: by hand, from RC2Z.eol and the templates (the
  prefixes are the string literals ending in `_` of RC2Z.eol and the EGL templates, 29 Nov 2026).
- Isabelle keywords, after a change of Isabelle or of the imports of the generated theories: run
  `dev-tools/isabelle-keywords/KW_Dump.thy` (replace `OUT_DIR` by a directory) with
  `isabelle process_theories -l RC_HOL-CSP -f KW_Dump.thy`, then
  `python3 dev-tools/isabelle-keywords/to_java.py <dir> <.../loader/IsabelleKeywords.java>`, which writes the outer
  keywords and prints the inner ones for `ReservedNames.ISABELLE_INNER`. Only identifiers are kept (a RoboChart
  name cannot be a symbol). The present lists: Isabelle2025-2, 29 Nov 2026.
- The IsaCircus theory (circusM2T.egl) imports other sessions; its keywords are not in the lists.

## 4. Skipping the checks

dev-tools `GenAll ... nocheck` skips them (development tests only, e.g. the deliberately invalid
`op_param_assign`); without the option a refused model gives the lines `CHECK ERROR <file>:<line> <message>`,
`CHECK REFUSED ...` and exit code 3. The plugin has no switch.

## 5. Tests

AG-dev `robochart-models/regression-tests/checks/` (own README): deliberately invalid models that must be refused
and two models that must be accepted; all regression models pass the checks (results in the README).
