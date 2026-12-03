# Trans core: assume scope, per-machine output, Verify

Decisions of Fang of 2 and 3 Dec 2026, implemented on branch `controller-layer` (e504de7, 00e4d4a and the Verify
fixes after them). This document keeps the design, the reasons and the checks.

## 1. Assume scope (Trans core only)

**Before.** RC2Z produced the assumptions and guarantees of the ITP 2026 paper in three places, all as an
`IfGuardedCommand` `True -> P [] False -> aviol -> Q` (printed `assume True (Q) (P)`; for guar `False -> gviol ->
STOP`, printed `guar True P`): after the reads at the head of Trans (Rule 53 and its core version 53-1); around each
statement of a transition action that reads variables (Rule 65, `createStmtInContextAsAction`), whose scope was that
statement only; around every assignment (`createAssignmentStmtAsAction`). The sequential composition after a
statement stayed outside its assume: `(SSTOP /\ (get_x?x -> assume True (Q) S)) ; K`. After a violated assumption
the transition therefore went on with K, which is not the `assume(I, Trans(n), Body)` of the paper; the paper's
GasAnalysis and running example needed hand edits (E1, G3, G4) that moved the rest of the transition into the assume.

**Decision.** assume and guar are an enrichment for the deadlock-freedom proof of the Trans core; only the Trans core
(Transc) changes. Trans, the nodes and the full HOL-CSP are unchanged.

**Now** (`createTransitionAsCircusAction4TransCore` with `createStmtCPS`, `triggerCore`, `assumeOf`, `guarOf` in
RC2Z.eol). For a transition `t: src -> tgt` with trigger `e?x` (possibly absent) and action `S1; ...; Sk`:

- continuation `K(k+1) = enter_tgt -> Transc(tgt)`;
- `K(i) = SSTOP /\ (get_Ri -> assume True (Transc n) (Si' ; K(i+1)))`, where Ri are the variables Si reads and Si'
  the statement without its reads (assignments keep their `guar True`); without reads `K(i) = Si' ; K(i+1)`;
- a sequence and a parenthesised statement have no context of their own and are folded from the right; an if
  statement, a communication, a call or a timed statement is translated as before and placed with its continuation
  under the outer assume;
- an input trigger: `e?x -> assume True (Transc n) ((SSTOP /\ guar True (set_x!x -> Skip)) ; rest)` (G3 of the
  paper); a trigger without input and internal transitions as before: `(e -> Skip) ; rest`.

The templates did not change: they recognise the same `IfGuardedCommand` shape, only its content is larger.

**Meaning with True.** Old and new Transc are equal when all conditions are True. Checked in Isabelle (no sorry):
parallel fixpoint induction on the two fixrec definitions (`parallel_fix_ind` with `\<lambda>x y. x = y`), then the
two functionals are equal by `simp` with the laws `Seq_assoc[symmetric]` (HOL-CSP's `Seq_assoc` turns right-nested
into left-nested), `Mprefix_Seq`, `SKIP_Seq`, `non_terminating_Interrupt_Seq_Mprefix[OF non_terminating_SSTOP_aux]`,
`read_def`, `write_def`, `write0_def`, `comp_def`, `if_True` and `Guard_Seq_left: (b & P) ; Q = b & (P ; Q)` (from
`Guard_def`): every sequential composition is pushed inwards, and both sides reach the same normal form. Proved for
ex10 (13 s) and for the GasAnalysis of COMPOSITE_RELEASE_TEST 14.2 (Test1/GasAnalysis/GasAnalysis.rct as of c0e67a0,
1:09) and of ChemicalDetector-autonomous8 (2:13), with the two general lemmas

    assume_scope_statement:     (SSTOP /\ (□v∈A → assume True Q (S v))) ; K = SSTOP /\ (□v∈A → assume True Q' (S v ; K))
    assume_scope_input_trigger: (□x∈B → (SSTOP /\ (□u∈{w x} → Skip))) ; R
                                  = □x∈B → assume True Q ((SSTOP /\ guar True (□u∈{w x} → Skip)) ; R)

for any read set, statement, continuation, fallback, input channel and write. That every model's old and new Transc
are equal is not one Isabelle theorem; it rests on these two constructs being the only change and on the instances.
When True is replaced by an invariant, the new form is the paper's `assume(I, Trans(n), Body)`.

**Checks (3 Dec 2026).** Full HOL-CSP unchanged on 47 models (byte-identical or the same tokens in another order).
The IsaCircus output prints the Transc paragraphs too, so they change there (same meaning with True; kept, decision of
Fang, 3 Dec 2026; whether IsaCircus keeps assume/guar at all is open). Trans-core verdicts unchanged on ex10, ex12,
Executive. With all conditions True, the GasAnalysis and LRE of 14.2 are not proved, before and after the change
alike: GasAnalysis can read `gs = []`, after which the model's own guard `gs ≠ []` blocks (a real deadlock of Transc
without the invariant); LRE needs the declaration `Det_Guard_to_GlobalDet, Guard_Det_to_GlobalDet [normalisation]` of
the ITP proof script. ITP GasAnalysis with only the four True replaced by the invariants of G3 and G4 (`size(gs) > 0`
at the assume after `gas?gs` and the guar of `set_gs`, at the assume at the read of `gs` and the guar of `set_anl`):
the method leaves one subgoal, sledgehammer gives `by (meson Status.exhaust)`, after write-back proved; the hand edits
G3 and G4 are no longer needed, and no guar on the output `turn_out` was needed. LRE with the ITP declaration: proved.

**Not done (waits for a decision with the IsaCircus backend).** Dropping assume/guar (and aviol, gviol) from the full
HOL-CSP and from IsaCircus: Rule 53 without the IfGuardedCommand, Rule 65 without its assume branch, guar only where
the prefix is `Transc_` and the statement belongs to a transition (the prefix stays `Transc_` after Rule 53-1, so the
owner must be checked too); the templates would drop the two abbreviations and skip aviol and gviol in chan_event.
Since the Z model is shared by the three templates, this changes the IsaCircus output too.

## 2. Per-machine output

**Why.** One Trans core for a whole controller declares the channels of all machines in one chan_event:
UVCController had 213 constructors, about 9 minutes and 10.9 GB to load; its machine speed alone, split by hand, 17
constructors, 6 s, 4.7 GB.

**What is generated** (`hol-csp_gen/`; the full HOL-CSP and IsaCircus outputs are unchanged):

- `HOLCSP_common_<model>`: given types, enumerations, records with the discrete cpo instance of their `_ext` type,
  constants and functions, once. The instances of int, nat, bool, real, char are in the library theory
  `RC_HOL-CSP.Discrete_Cpo_Instances`, which RoboChart_Library does not import (RoboChart_Library holds only what is
  specific to RoboChart; the full HOL-CSP and older generated theories declare these instances themselves).
- per state machine `HOLCSP_trans_core_<machine FQN>`: its node identifiers, a chan_event with only the channels its
  Transc paragraphs use (and share), assume, guar, SSTOP, its Transc paragraphs (one per node container), their two
  lemmas and the DDLF block. Lemma names as in the whole-model file before.
- per operation definition `HOLCSP_trans_core_<operation FQN>`: an operation has Transc paragraphs too (c7).
- per state machine `HOLCSP_stm_core_<machine FQN>`: the machine's own semantics without memory and without
  controller: node identifiers, node processes, Trans, composeNodes, ncCoreBehaviour (Chapter 4 Rule 41); for a
  composite state also the inner levels (their nodes, composeNodes, ncCoreBehaviour, ncBehaviour). Event names as in
  the full HOL-CSP (for a machine of a controller the connection names; a machine's own names are a later step, variant
  (ii) of CONTROLLER_PLAN 7.10). An stm core whose nodes call an operation is not supported yet (GENERATOR ERROR line).
- the Trans core of the whole model is no longer generated.

**How the paragraphs are sorted: attribute `owner` of `Para`.** In the Z model the section is a flat list of
paragraphs and a controller is one process paragraph with a flat list of action paragraphs; ownership could only be
guessed from the name suffix `_<FQN>` and from the order. The suffix is ambiguous when the FQN of one machine is a
suffix of another's, and the order is not guaranteed by the metamodel. Options considered: (1) name suffix in the
templates (small change, silently wrong on ambiguity or on a later renaming); (2) a metamodel attribute set by RC2Z
(chosen); (3) the templates reading the RoboChart model and recomputing the names (two copies of the naming rules);
(4) one process paragraph per machine (changes the full HOL-CSP and IsaCircus). Option 2 records the owner where
RC2Z knows it: `currentOwner` is set by the four translation operations of the components and restored at their end;
`markOwner` in the operations that create paragraphs (`createActionPara`, `createChannelPara`, `createChanSetPara`,
the NIDS free type) writes it. Values: the FQN of a state machine (of the instance for a StateMachineRef), or
`controller <FQN>`, `operation <FQN>`, `module <FQN>`; unset for types, constants, functions and the channel
terminate. The attribute is documented in `circus_metamodel.ecore` (GenModel documentation, which EMF code generation
copies into the Javadoc) and is not printed in any output.

**Channels of a split file.** Every name that occurs in the selected paragraphs (and in the channel sets they name) is
collected; a channel is declared if its name is among them, at its first declaration in the order of the channel
paragraphs.

**Checks (3 Dec 2026).** 47 models: full HOL-CSP and IsaCircus unchanged by the split; a static check (every name of
the full HOL-CSP that a split file uses is declared there or in the common theory; every Transc identical to the one
of the whole-model file) passes on all models (c7: the stm core calls an operation, reported). Loaded in Isabelle:

| Machine | Trans core constructors | verdict | time, peak | stm core constructors | load, peak |
|---|---|---|---|---|---|
| ex10 | 11 | counterexample | 28 s, 4.8 GB | 18 | 0:04, 4.8 GB |
| ex12 | 8 | deadlock free | 25 s, 4.4 GB | 14 | 0:04, 4.5 GB |
| Executive exec | 14 | deadlock free after `using Mode.exhaust by blast` | 99 s (3 loads), 5.0 GB | 30 | 0:11, 5.1 GB |
| Executive relay | 19 | deadlock free | 32 s, 4.6 GB | 25 | 0:07, 5.1 GB |
| UVCController pub | 25 | deadlock free | 35 s, 5.0 GB | 32 | 0:13, 5.2 GB |
| UVCController sound | 16 | deadlock free | 32 s, 5.0 GB | 28 | 0:12, 5.0 GB |
| UVCController speed | 16 | deadlock free | 44 s, 4.9 GB | 32 | 0:13, 5.4 GB |
| UVCController uvc | 19 | deadlock free (find_counterexample at its 60 s limit) | 231 s, 8.3 GB | 33 | 0:15, 5.0 GB |

## 3. Verify

- One general proof method in the generated lemma (`deadlock_free_trans` under `ddlf_timeout`, 60 s); what it leaves
  is given to sledgehammer (provers cvc5, vampire, e), the full suggestion is written back and the file loaded again
  (decision of Fang: no special cases for particular goals in the generator). A lemma whose `_findcounterexample`
  lemma found a definite counterexample in the first load (nitpick, not potentially spurious, or quickcheck) is
  COUNTEREXAMPLE without sledgehammer.
- Counting rule: results are counted lemma by lemma from the `DDLF_RESULT` lines that the theory prints (PROVED,
  ORACLE, FAILED, TIMEOUT, MISSING; `DDLF_EXPECTED` gives their number), never from the absence of errors in a log; a
  lemma without a line counts as not checked.
- Two paths, one verdict: the plugin loads through the Isabelle server, dev-tools DdlfCheck through process_theories
  (`--server` uses the plugin's path). The server does not enter a lemma whose proof fails, so its DDLF_RESULT is
  MISSING; with a "Failed to finish proof" error in the lemma's lines it is counted as FAILED, as on the batch path.
  process_theories copies each `-f` file into a private folder, so the common theory imported by a split file is
  passed with `-f` too.
