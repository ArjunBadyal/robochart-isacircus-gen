# Operation calls in the Trans core: options (29 Nov 2026, for Fang's decision)

Analysis only: nothing here is implemented, proved or run. Lemmas named "draft" are statements, not proved.

## 1. The present state (controller-layer 37317e6)

- Every defined operation is a node container, so Rule 53-1 (createTransitionsCoreAsActionPara) already gives it its
  own `Transc_<op FQN>` and its own lemma `<version>_<op FQN>_trans_core_ddlf`, in the same locale
  `trans_core_action`, before the callers (checked on the generated Trans cores of ctl_op: Reset_C, Inc, Twice before
  m_C; op_nested: Inner, Mid, Outer before n_CN; c7; mod_op: Twice before mo_CO).
- In the caller's `Transc`, a call `stm_op_<FQN>` in a transition action is printed as `Skip`
  (circusM2T_HOLCSP_trans_core.egl, parseCallAction). Calls in entry, during and exit actions never occur in a `Transc`
  (state actions are on the node side, not in Trans), with or without this abstraction.
- The operation's `Transc` does not depend on the arguments (parameters are memory variables, read through get
  channels; in the Trans core every value read is arbitrary), so one lemma per operation covers all calls.
- The Trans core check is a check of complete guards in every node (the full Trans is trivially deadlock free, see
  the comment above Rule 53-1); "a deadlock in an operation" below means a node of the operation in which no
  transition is enabled for some values.
- `deadlock_free'` (Proof_Methods.thy line 60): `df_step_param_intro` on the one family `Transc_<c>`, then `simp_all`
  with the normalisation rules (they push `;` through prefixes, guards and `SSTOP △`), then `auto intro!: reduction`.
  `Transc_<op>` is `[simp del]`, so a call left in the caller's `Transc` stays an opaque `Transc_<op>·i ; K`, which no
  reduction rule matches.

## 2. Library search (lemma for sequential composition)

| Lemma | Where | Statement | Usable as is? |
|---|---|---|---|
| `deadlock_free⇩S⇩K⇩I⇩P⇩S_Seq` | `~/Git/HOL-CSP-YORK/RC_HOL-CSP/RS_Deadlock_Freeness.thy` line 50 | `deadlock_free⇩S⇩K⇩I⇩P⇩S P ⟹ deadlock_free⇩S⇩K⇩I⇩P⇩S Q ⟹ deadlock_free⇩S⇩K⇩I⇩P⇩S (P ❙; Q)` | only in the HOL-CSP-YORK copy, which is not the RC_HOL-CSP registered in ROOTS (AG-dev's copy lacks this theory) |
| `deadlock_free_Seq` | same file, line 82 | `deadlock_free⇩S⇩K⇩I⇩P⇩S P ⟹ deadlock_free Q ⟹ deadlock_free (P ❙; Q)` | same |
| `deadlock_free⇩S⇩K⇩I⇩P⇩S_Seq⇩p⇩t⇩i⇩c⇩k` | AFP `HOL-CSP_PTick/CSP_PTick_Deadlock_Results.thy` line 79 | `deadlock_free⇩S⇩K⇩I⇩P⇩S P ⟹ (⋀r. r ∈ ✓s(P) ⟹ deadlock_free⇩S⇩K⇩I⇩P⇩S (Q r)) ⟹ deadlock_free⇩S⇩K⇩I⇩P⇩S (P ❙;⇩✓ Q)`; with `Seq⇩p⇩t⇩i⇩c⇩k_const` (`Basic_CSP_PTick_Laws.thy` line 50, `P ❙;⇩✓ (λr. Q) = P ❙; Q`) the plain `❙;` | HOL-CSP_PTick is not an ancestor of RC_HOL-CSP (`RC_HOL-CSP = HOL-CSP_RS + …`, `HOL-CSP_PTick = HOL-CSP_RS + …`); it would have to be added to the ROOT |
| `deadlock_free⇩S⇩K⇩I⇩P⇩S_FD` | AFP `HOL-CSP/CSP_Assertions.thy` line 678 | `deadlock_free⇩S⇩K⇩I⇩P⇩S P ⟷ DF⇩S⇩K⇩I⇩P⇩S UNIV UNIV ⊑⇩F⇩D P` | yes |
| `GlobalNdet_refine_FD` | AFP `HOL-CSP/CSP_Monotonies.thy` line 588 | `a ∈ A ⟹ ⊓a ∈ A. P a ⊑⇩F⇩D P a` | yes |

Not found in RC_HOL-CSP (AG-dev) or the AFP: a rule for `;` in the inductive form used by `deadlock_free'`
(`DFI⇧✓ X ⊑⇩F⇩D P ❙; Q`, `DFI⇧*⇧✓ X ⊑⇩F⇩D P ❙; Q`), and any law relating a process with `Skip` in some position to the
process with another process there. The Seq lemmas above compose two processes whose deadlock freedom is known; at a
call site the second process is the continuation (`enter_<tgt> → Transc·<tgt>`), whose deadlock freedom is what is
being proved, so they do not apply directly.

Draft lemmas (statements only):

- (S1) `deadlock_free⇩S⇩K⇩I⇩P⇩S Q ⟹ DFI⇧*⇧✓ X ⊑⇩F⇩D K ⟹ DFI⇧*⇧✓ X ⊑⇩F⇩D Q ❙; K`
- (S2) `deadlock_free⇩S⇩K⇩I⇩P⇩S Q ⟹ DFI⇧✓ X ⊑⇩F⇩D K ⟹ DFI⇧✓ X ⊑⇩F⇩D Q ❙; K`
- (S3) `deadlock_free⇩S⇩K⇩I⇩P⇩S (⊓n ∈ UNIV. P n) ⟹ deadlock_free⇩S⇩K⇩I⇩P⇩S (P m)` (from the two AFP lemmas above and `trans_FD`)

Why I expect S1 and S2 to hold (an argument, not a proof): Q is divergence free and never refuses everything before
it terminates, so a failure of `Q ❙; K` that refuses every event either lies in K after Q terminated (and K's
failures are those of `DFI X` shifted by Q's trace, which `Iter⇩S⇩K⇩I⇩P⇩S` absorbs by taking more iterations), or is
a failure of Q with some event not refused (covered by `Iter⇩S⇩K⇩I⇩P⇩S i` for i longer than the trace). If Q terminates
at once, `Q ❙; K = K`, hence the premise on K for S2 in the form `DFI⇧✓`.

## 3. The options

### A: the call is Skip; the operations' lemmas as premises

Generator: nothing new for the lemmas (they exist already); a composition theorem would have to be added.

Is the conclusion right? The caller's lemma alone says nothing about the operations. Together with the operations'
lemmas, nothing is missed in the sense of the check: a node of an operation without an enabled transition fails
the operation's own lemma. But "the caller with its operations is deadlock free" is then not a theorem. It follows
from the two lemmas only by a law of the form "if `C[Skip]` is deadlock free and Q is deadlock free (termination
allowed), then `C[Q]` is". That law is false for an arbitrary context C: with a parallel context, e.g.
`C[X] = X ⟦{a}⟧ (b → Skip)` and `Q = a → Skip`, `C[Skip]` is deadlock free and `C[Q]` deadlocks. It holds, I expect,
for the shapes of a `Transc` (prefix, guard, external choice, `SSTOP △`, `;`, no parallel composition, no hiding),
but it cannot be stated as one HOL lemma without a syntax of contexts. Proving it for a given caller is option C.

Effect on `deadlock_free'`: none.

Work: 0.5 day (documentation: which lemmas together make the result; the generated theory lists them); the
general substitution law: research, a deep embedding of the Transc shapes, several days, not estimated reliably.

### B: the operation's Transc in the caller's Transc

The caller's `Transc` calls `Transc_<op>·NID_<initial junction of op>` at the call site (the operation ends with its
final state's `terminate → Skip`, then K follows).

Is the conclusion right? Yes: one theorem about the caller with the operations' transition cores in place.

Effect on `deadlock_free'`: it does not go through. After normalisation the goal contains `Transc_<op>·i ❙; K`.
Unfolding `Transc_<op>` gives `Transc_<op>·j ❙; K` at the operation's recursive calls, which are no members of the
caller's family, so `df_step_param_intro` on the caller's family cannot fold them. A joint family is needed, indexed
by the caller's nodes and by (node of the operation, call site), generated with its own unfolding equations, and the
method extended to that index; with nested operations the index grows with the depth; a recursive operation (call
cycle) gives an unbounded stack and is not covered.

Work: generator 2-3 days (the joint family and its equations), method 2-3 days, tests 1 day; about one week, with
risk; the guards of an operation are checked again at every call site.

### C (recommended): B's term, with the operation's lemma used inside the proof

The caller's `Transc` calls `Transc_<op>·NID_<initial junction>`, as in B. In the proof, the call is not unfolded: the
new reduction rules S1 and S2 split `Transc_<op>·i ❙; K` into the premise `deadlock_free⇩S⇩K⇩I⇩P⇩S (Transc_<op>·i)`
and the usual goal for K; the premise is discharged by S3 from the operation's own lemma, which comes earlier in the
theory (callees first, as now).

Is the conclusion right? Yes, as B: one theorem about the caller with the operations' transition cores in place, and
no external composition law. A node of an operation without an enabled transition fails the operation's lemma, and
then the caller's lemma cannot be proved.

Effect on `deadlock_free'`: S1 and S2 join the `reduction` set (RC_HOL-CSP library, `Proof_Methods.thy` or
`NcCore_Methods.thy`); the method gets a parameter for the operations' facts, e.g.
`apply (deadlock_free' P_def: Transc_m.simps ops: Twice_init_ddlf)`, with `Twice_init_ddlf` generated as
`deadlock_free⇩S⇩K⇩I⇩P⇩S (Transc_Twice·NID_i0_Twice)` by S3. Callers without calls in transition actions: the
lemma text is unchanged; whether the extra reduction rules change the search on existing proofs must be checked by
loading all regression Trans cores again (S1 and S2 match only a `;` that normalisation could not remove).

Not covered: recursive operations (a call cycle: the operation's lemma would be needed for itself); whether
RoboChart allows them is not checked.

Work: S1-S3 proved, about 1 day (S1 and S2 by failures, in the style of `deadlock_free⇩S⇩K⇩I⇩P⇩S_Seq`; S3 a few lines);
generator 0.5 day (the call printed as `Transc_<op>·NID_…`, the `*_init_ddlf` lemmas, the `ops:` argument); tests
1 day (mod_op, c7, op_nested; a negative test, an operation with incomplete guards, whose caller lemma must fail;
the regression Trans cores loaded again). About 2.5-3 days.

## 4. Summary

| | Conclusion | Misses a deadlock of an operation? | `deadlock_free'` | Work |
|---|---|---|---|---|
| present (Skip, op lemmas exist) | caller's lemma and operations' lemmas separately | no, if all lemmas are checked; the combination is not a theorem | unchanged | none |
| A | as present, plus a composition law | no; the law is false for general contexts, needs the Transc shapes | unchanged | 0.5 day, plus research for the law |
| B | one theorem, operations inlined | no | does not go through; joint family needed | about 1 week, recursion not covered |
| C | one theorem, operations inlined | no | new reduction rules S1, S2 and a parameter `ops` | 2.5-3 days, recursion not covered |
