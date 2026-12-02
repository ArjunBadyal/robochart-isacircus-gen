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

## Fixed: models whose definitions are in other files (HH)

A model that uses definitions of other files (an interface, a record or enumeration type, a state machine referenced
by a controller) is now translated with the definitions it references, and only with those. Before, the referenced
files were absorbed only for a model with a module, so such a model stopped in M2M ("Called feature 'name' on
undefined object", "Called method 'FQN' on undefined object"): a state machine requiring an interface of another
file with a variable without initial value; a variable of a record type of another file whose field type is in a
third file (AgriRobot UVCController.rct, Controller.rct); a controller whose state machines are all in another file
(AgriRobot Modeswitcher.rct). And in a model with a module, the types and functions of every absorbed file were
declared, used or not. The output of models without references to other files is unchanged.

Required constants (JJ, fixed 29 Nov 2026, 204b98e): the constants of the required interfaces of a state machine
are declared as consts, each name once (a constant that a controller declares and a machine requires is declared by
the controller only). Before, a state machine without controller that requires a constant did not load (the LRE models
`LRE/lre_beh.rct` and `LRE_2D_coordToPair/lre_beh.rct`, neither of which is the ITP input; the ITP LRE model is
`Test1/lre_beh_complete.rct`: "Extra variables on rhs" in the fixrec of Trans). Now LRE/lre_beh.rct (not ITP) loads (HOL-CSP; the Trans core up to
its deadlock-freedom lemma, which is not proved, as expected for guards over real numbers and constants); LRE_2D_coordToPair/lre_beh.rct (not the ITP input)
gets past Trans and stopped at ncCoreBehaviour on a different issue (QQ, fixed, below). Full regression: all other
models unchanged.

Write synchronisation of a required variable in a flat machine (QQ, fixed 30 Nov 2026): when a node writes a
required variable that a guard reads, ncCoreBehaviour uses `setL_v` (Rule 41); it was declared only for machines
with a composite state (OO) and printed without its value. Now `setL_v` and `setR_v` of a required variable are
declared when the output uses them (docs/SEMANTICS_DIFFERENCES.md entry 27). The write synchronisation agrees with
RoboTool's CSP-M. Full regression: only LRE_2D_coordToPair/lre_beh.rct (not the ITP input) changes; its HOL-CSP theory now loads.

Known limitations: a model with very many channels may not load in Isabelle on a machine with 15 GB (AgriRobot.rct,
996 channel constructors: killed by the OOM killer).

Statement sequences (item 4, 30 Nov 2026, decision of Fang; docs/SEMANTICS_DIFFERENCES.md entry 37): a sequence and
a statement in parentheses have no context of their own, as in RoboTool's CSP-M; each statement reads its own
variables. Before, the variables of the whole sequence were read first (on a transition inside an extra
`assume True`) and again by each statement. Only reads and assumes are removed (models with sequences whose
statements read variables: GasAnalysis, LRE, DTI MakePlan, the AgriRobot publisher, several regression models); the
ITP Trans-core configurations give the results of the paper as before.

## Fixed: Verify (deadlock-freedom check of the Trans core)

Three problems of Verify in the version released on main (`RunIsabelleHandler`, plugin 1.0.0.202611271208 and
earlier), found on 1 Dec 2026 (report `reports/2026-12-01-method-split-test.md` in claude-context):

1. The sledgehammer proof was cut at `by `: `extractTryThis` took the text from "by " on, so a suggestion
   `using Mode.exhaust by blast` was written back as `by blast` and its facts were lost (on the AgriRobot Executive
   the written-back `by blast` does not prove the goal).
2. After writing the sledgehammer proof back into the file, Verify reported DEADLOCK FREE without loading the file
   again, so a written-back proof that fails was reported as a success.
3. Only the first `_ddlf` lemma of the file and only its first remaining subgoal were handled; the other lemmas
   (one per state machine) and the other subgoals were not.

Now (`verify/DdlfVerifier`, shared by the plugin and the batch tool `dev-tools` `DdlfCheck`): every `_ddlf` lemma
and every remaining subgoal is handled; the full "Try this:" proof is taken (with its `using …` part); after the
write-back the file is loaded again and only a DDLF_RESULT PROVED line counts (lines of a lemma that is not proved
are taken back). The verdict per lemma is DEADLOCK FREE, COUNTEREXAMPLE (nitpick, not potentially spurious, or
quickcheck in the lemma's `_findcounterexample`) or INCONCLUSIVE (everything else).

Time limit (decision of Fang, 2 Dec 2026): the proof method of each lemma (and `find_counterexample`) runs under
`ddlf_timeout` (RC_HOL-CSP `Proof_Methods`, 60 s; loading the definitions is not limited); a method stopped by it is
reported as TIMEOUT, verdict INCONCLUSIVE, and sledgehammer is not tried. The whole Verify run has only a wide safety
limit (2 h) and a memory guard (stops when MemAvailable falls below 1500 MB); the check runs on the Isabelle server
started by the plugin and is stopped through the server's `cancel` command. Before, each load of the theory had a
fixed time limit and the process was killed.

## Known limitations

- IsaCircus output of a model with two or more controllers or with a module: all action paragraphs are in the
  locale of the last controller, the locales of the others are empty (defect 10 of docs/CONTROLLER_PLAN.md). The
  HOL-CSP and Trans-core theories are not affected: they contain every controller.
- Very large models: see the section on HH above.
- Models that need more memory than a 15 GB machine has: AgriRobot `Modeswitcher.rct` (a controller with five
  machines) generates, but neither its HOL-CSP nor its Trans-core theory loads on a 15 GB machine. The memory guard
  stopped both (HOL-CSP at 12.3 GB after 774 s near the fixrec of the Trans of one machine, Trans core at 12.6 GB after
  405 s after its datatype declarations; 30 Nov 2026). Loading it needs a machine with more memory; it is not loaded
  on the 15 GB workstation any more. Likewise AgriRobot.rct (module, 996 channel constructors: killed by the OOM
  killer).
