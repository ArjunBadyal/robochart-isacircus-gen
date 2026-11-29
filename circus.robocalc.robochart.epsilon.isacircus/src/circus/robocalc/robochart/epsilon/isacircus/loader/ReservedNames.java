package circus.robocalc.robochart.epsilon.isacircus.loader;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The one list of names that a RoboChart model must not use, because the generated theories would break or mean
 * something else (29 Nov 2026, Fang's point 3.2; documented in docs/RESERVED_NAMES.md, which says how each list was
 * obtained and how to update it). Used by ModelChecks before every generation (plugin and dev-tools GenAll).
 *
 * The generator prints most model names with a prefix or the FQN of their container (get_x_<FQN>, NID_s_<FQN>,
 * e_<FQN>__in, Trans_<FQN>, ...); only the names of types (TypeDecl: enumerations, records, primitive and named
 * types, enumeration literals) and of functions are printed bare. A name of the model is refused if
 *   (1) any name equals a name of the generator (GENERATOR: share, terminate, aviol, gviol, SSTOP, assume, guar,
 *       ...), as decided by Fang for every kind of name;
 *   (2) any name contains "__", or begins or ends with "_" (the separators of the generated names: n__id,
 *       internal__, e_<FQN>__in, b__a, ...);
 *   (3) a bare name (type, literal, function) equals a name of HOL/HOL-CSP printed by the templates (HOL_CSP) or an
 *       Isabelle keyword of the theories' context (ISABELLE_INNER, ISABELLE_OUTER), or begins with a prefix of the
 *       generated names (PREFIXES), or is an event's name followed by _in or _out (the channels of an event of a
 *       machine alone: e_in, e_out);
 *   (4) a variable, constant or parameter is named <p><v> with p a prefix of the memory channels (VAR_PREFIXES) and
 *       v the name of another variable, constant or parameter: its bound name <p><v>_<FQN> would be the channel of
 *       v (in Isabelle and in CSP-M a bound name equal to a constant is read as the constant).
 * Other names (events, states, machines, ...) that equal an Isabelle keyword are accepted: they never occur bare
 * (e.g. an event done is printed done_in, done_<FQN>__in; a state lemma NID_lemma_<FQN>).
 * Rule (4) compares the names of the whole model, not per container, so it can refuse a pair that would not collide
 * (two different machines); renaming one of them is always enough.
 */
public final class ReservedNames {

	private ReservedNames() {}

	/** Names printed by the templates and RC2Z.eol themselves, with their meaning. */
	public static final Map<String, String> GENERATOR = new LinkedHashMap<>();
	static {
		for (String[] e : new String[][] {
			{"share", "the share event (Chapter 4 Rule 41, SSTOP)"},
			{"terminate", "the terminate event (end of the manual)"},
			{"terminate_channel", "a generated channel set"},
			{"aviol", "the assumption-violation event of assume"},
			{"gviol", "the guarantee-violation event of guar"},
			{"SSTOP", "the abbreviation SSTOP = SSTOP_aux share"},
			{"SSTOP_aux", "the RC_HOL-CSP process SSTOP_aux"},
			{"assume", "the abbreviation assume"},
			{"guar", "the abbreviation guar"},
			{"chan_event", "the datatype of all channels"},
			{"actions", "the locale of the HOL-CSP theory"},
			{"trans_core_action", "the locale of the Trans-core theory"},
			{"rn_a", "a bound name of the generated renamings"},
			{"rn_b", "a bound name of the generated renamings"},
			{"discrete_cpo", "the class instantiated for every type"},
			{"internal", "the internal event of a transition without trigger"},
			{"enter", "the flow event enter (Chapter 4 Rule 41)"},
			{"entered", "the flow event entered"},
			{"exit", "the flow event exit"},
			{"exited", "the flow event exited"},
			{"interrupt", "the flow event interrupt"},
		}) {
			GENERATOR.put(e[0], e[1]);
		}
	}

	/** Names of HOL, HOLCF and HOL-CSP that the templates print unqualified (types, constants, processes). */
	public static final Set<String> HOL_CSP = new TreeSet<>(Arrays.asList(
		"Skip", "STOP", "SKIP", "SKIPS", "DF", "True", "False", "UNIV", "Suc", "range", "fst", "snd",
		"int", "nat", "bool", "real", "char", "string", "set", "list", "unit", "option", "process", "event",
		"Mprefix", "Mndetprefix", "Det", "Ndet", "Seq", "Sync", "Hiding", "Renaming", "Interrupt", "GlobalNdet",
		"GlobalDet", "Guard", "write", "write0", "read", "ndet_write", "Relational_Renaming"));

	/**
	 * Isabelle keywords in the context of the generated HOL-CSP theories (imports RC_HOL-CSP.RoboChart_Library,
	 * HOL.Real), identifiers only: the outer syntax (commands and minor keywords) and the inner syntax (delimiters of
	 * the term language). Dumped from Isabelle2025-2 on 29 Nov 2026 by dev-tools/isabelle-keywords/KW_Dump.thy.
	 */
	public static final Set<String> ISABELLE_INNER = new TreeSet<>(Arrays.asList(
		"ALL", "ARG_MAX", "ARG_MIN", "CHAR", "CHR", "CONST", "CSUM", "DEFL", "EX", "FIX", "FLIFT", "GCD", "GREATEST",
		"INF", "INFM", "INT", "If", "Int", "LAM", "LCM", "LEAST", "LIFTDEFL", "LIM", "LUB", "MAX", "MIN", "MOST", "O",
		"OFCLASS", "OO", "PROD", "PROP", "SEQ", "SIGMA", "SOME", "SORT_CONSTRAINT", "STR", "SUM", "SUP", "Skip", "TERM",
		"THE", "TYPE", "TYPEREP", "UN", "Un", "XCONST", "andalso", "at", "case", "choose", "determ", "div", "dvd",
		"else", "ftF", "gchoose", "if", "in", "initial_segment_of", "let", "mod", "o", "of", "on", "oo", "orelse",
		"permutes", "powi", "respects", "respects2", "setinterleaves", "tF", "then"));

	public static final Set<String> ISABELLE_OUTER = new TreeSet<>(Arrays.asList(IsabelleKeywords.OUTER));

	/** Prefixes of generated names, each followed by the name of a model element (RC2Z.eol and the templates);
	 * rule (3). */
	public static final List<String> PREFIXES = Collections.unmodifiableList(Arrays.asList(
		"get_", "set_", "set_EXT_", "setL_", "setR_", "enter_", "entered_", "enteredL_", "enteredR_", "exit_",
		"exited_", "interrupt_", "NID_", "NIDS_", "Trans_", "Transc_", "Memory_", "sharedMemory_",
		"sharedVarMemory_", "varMemory_", "modMemory_", "ctrlMemory_", "Inactive_", "InactiveJct_", "InactiveFn_",
		"Active_", "Activation_", "Termination_", "Behaviour_", "During_", "Exiting_", "Entering_", "Interrupted_",
		"RunEntered_", "composeNodes_", "composeMachines_", "composeControllers_", "renamingMachine_",
		"renamingController_", "ncCoreBehaviour_", "ncBehaviour_", "ncBehaviourProc_", "machineBody_", "stateful_",
		"prefixedTransAction_", "stm_", "stm_op_", "module_", "module_action_", "Buffer_", "param_", "seq_", "pre_",
		"Not_", "below_"));

	/** Prefixes of the memory channels of a variable, constant or parameter v: get_v_<FQN>, ...; rule (4). */
	public static final List<String> VAR_PREFIXES = Collections.unmodifiableList(Arrays.asList(
		"get_", "set_", "set_EXT_", "setL_", "setR_"));

	/** Suffixes of the channels of an event of a machine alone (e_in, e_out); rule (3). */
	public static final List<String> SUFFIXES = Collections.unmodifiableList(Arrays.asList("_in", "_out"));

	/** What a name clashes with by rule (1), or null. */
	public static String generatorName(String name) {
		if (GENERATOR.containsKey(name)) return "a name of the generator (" + GENERATOR.get(name) + ")";
		return null;
	}

	/** What a bare name (type, literal, function) clashes with by the first part of rule (3), or null. */
	public static String bareReservedAs(String name) {
		if (HOL_CSP.contains(name)) return "a name of HOL/HOL-CSP printed by the generator";
		if (ISABELLE_INNER.contains(name)) return "an Isabelle keyword (inner syntax of the theories)";
		if (ISABELLE_OUTER.contains(name)) return "an Isabelle keyword (outer syntax: command or keyword)";
		return null;
	}

	/** What a name violates by rule (2), or null. */
	public static String separatorProblem(String name) {
		if (name.contains("__")) return "it contains \"__\"";
		if (name.startsWith("_") || name.endsWith("_")) return "it begins or ends with \"_\"";
		return null;
	}
}
