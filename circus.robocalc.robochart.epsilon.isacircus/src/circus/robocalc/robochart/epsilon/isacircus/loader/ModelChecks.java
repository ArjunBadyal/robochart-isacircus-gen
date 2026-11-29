package circus.robocalc.robochart.epsilon.isacircus.loader;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.xtext.diagnostics.Severity;
import org.eclipse.xtext.nodemodel.INode;
import org.eclipse.xtext.nodemodel.util.NodeModelUtils;
import org.eclipse.xtext.resource.XtextResource;
import org.eclipse.xtext.util.CancelIndicator;
import org.eclipse.xtext.validation.CheckMode;
import org.eclipse.xtext.validation.IResourceValidator;
import org.eclipse.xtext.validation.Issue;

/**
 * The checks made before every generation (29 Nov 2026, Fang's point 3; plugin handler and dev-tools GenAll):
 *
 * (1) RoboTool's own checks of the model: every file that RctLoader read (the selected file, its package and the
 *     imported packages) is loaded again into one resource set of the RoboChart language, the references are
 *     resolved, and each file is validated by Xtext's IResourceValidator with CheckMode.ALL, which is what the
 *     RoboTool editor runs: syntax errors, linking errors (unresolved names) and the RoboChart validator
 *     (well-formedness conditions of the reference manual). RctLoader's in-memory resource is not used for this,
 *     because it is not an XtextResource (the validator would check nothing: found 28 Nov 2026 with the tool
 *     validate-rct in AG-dev, robochart-models/controller-fdr/validate-rct/).
 * (2) The names of the model against ReservedNames (rules 1-4 there).
 *
 * Errors of (1) and (2) refuse the generation; warnings of (1) are reported and the generation goes on.
 */
public final class ModelChecks {

	private ModelChecks() {}

	/** One problem: severity ERROR or WARNING, file name, line (0 if unknown), message. */
	public static final class Problem {
		public final String severity;
		public final String file;
		public final int line;
		public final String message;

		Problem(String severity, String file, int line, String message) {
			this.severity = severity;
			this.file = file;
			this.line = line;
			this.message = message;
		}

		@Override
		public String toString() {
			return severity + " " + file + ":" + line + " " + message;
		}
	}

	/** The result of the checks. */
	public static final class Report {
		public final List<Problem> errors = new ArrayList<>();
		public final List<Problem> warnings = new ArrayList<>();
		public final List<String> checkedFiles = new ArrayList<>();

		public boolean hasErrors() {
			return !errors.isEmpty();
		}

		/** All problems, errors first, one per line; at most max lines (0: all), then a line with the rest. */
		public String text(int max) {
			StringBuilder sb = new StringBuilder();
			List<Problem> all = new ArrayList<>(errors);
			all.addAll(warnings);
			int n = 0;
			for (Problem p : all) {
				if (max > 0 && n == max) {
					sb.append("... and ").append(all.size() - max).append(" more (see the console)\n");
					break;
				}
				sb.append(p).append('\n');
				n++;
			}
			return sb.toString();
		}
	}

	/**
	 * Checks (1) and (2) on the given files (RctLoader.Result.loadedFiles). sets: resource sets of the RoboChart
	 * language (RuntimeResourceSets in the plugin, the standalone injector in dev-tools). All source files of the
	 * project (projectRoot, the folders RctLoader excludes left out) are loaded into the same resource set, so that
	 * the references of the checked files resolve as in the RoboTool editor, whose index has the whole project: a
	 * file of the closure (e.g. of the same package) may refer to a file outside it (found 29 Nov 2026 with
	 * ChemicalDetector's GasAnalysis.rct: Location.rct uses an interface of another file). Only the given files are
	 * validated and their names checked. selected: the file the user chose.
	 */
	public static Report check(Supplier<ResourceSet> sets, Collection<File> files, File projectRoot, File selected) {
		Report r = new Report();
		ResourceSet rs = sets.get();
		List<Resource> resources = new ArrayList<>();
		java.util.Set<String> given = new java.util.HashSet<>();
		for (File f : files) {
			resources.add(rs.getResource(URI.createFileURI(f.getAbsolutePath()), true));
			r.checkedFiles.add(f.getName());
			given.add(f.getAbsolutePath());
		}
		if (projectRoot != null) {
			List<File> all = new ArrayList<>();
			RctLoader.collectSources(projectRoot, all);
			for (File f : all) {
				if (!given.contains(f.getAbsolutePath())) rs.getResource(URI.createFileURI(f.getAbsolutePath()), true);
			}
		}
		EcoreUtil.resolveAll(rs);
		for (Resource res : resources) {
			validate(res, r);
		}
		checkNames(resources, r, selected.getName());
		return r;
	}

	/**
	 * Check (1) on the selected file alone (the other source files of the project only for resolution), for a model
	 * that RctLoader could not load (unresolved references): its syntax and linking errors, with their lines. The
	 * names are not checked.
	 */
	public static Report checkAlone(Supplier<ResourceSet> sets, File selected, File projectRoot) {
		Report r = new Report();
		ResourceSet rs = sets.get();
		Resource res = rs.getResource(URI.createFileURI(selected.getAbsolutePath()), true);
		r.checkedFiles.add(selected.getName());
		if (projectRoot != null) {
			List<File> all = new ArrayList<>();
			RctLoader.collectSources(projectRoot, all);
			for (File f : all) {
				if (!f.getAbsolutePath().equals(selected.getAbsolutePath())) {
					rs.getResource(URI.createFileURI(f.getAbsolutePath()), true);
				}
			}
		}
		EcoreUtil.resolveAll(rs);
		validate(res, r);
		return r;
	}

	private static void validate(Resource res, Report r) {
		String name = res.getURI().lastSegment();
		if (!(res instanceof XtextResource)) {
			r.errors.add(new Problem("ERROR", name, 0, "not loaded as a RoboChart resource ("
				+ res.getClass().getSimpleName() + "); the RoboChart checks cannot run"));
			return;
		}
		IResourceValidator v = ((XtextResource) res).getResourceServiceProvider().getResourceValidator();
		for (Issue i : v.validate(res, CheckMode.ALL, CancelIndicator.NullImpl)) {
			int line = i.getLineNumber() == null ? 0 : i.getLineNumber();
			if (i.getSeverity() == Severity.ERROR && "Error executing EValidator".equals(i.getMessage())) {
				// an exception inside RoboTool's validator (Xtext's CompositeEValidator turns it into this error),
				// not a finding about the model: e.g. a ClassCastException on an enumeration value EnumExp in
				// mm_enums (29 Nov 2026). Reported as a warning; the other checks still apply.
				r.warnings.add(new Problem("WARNING", name, line, "RoboTool's validator failed internally (\""
					+ i.getMessage() + "\"); some of its checks did not run on this file"));
			} else if (i.getSeverity() == Severity.ERROR) {
				r.errors.add(new Problem("ERROR", name, line, i.getMessage()));
			} else if (i.getSeverity() == Severity.WARNING) {
				r.warnings.add(new Problem("WARNING", name, line, i.getMessage()));
			}
		}
	}

	/** A named element of the model: its name, kind (metaclass), file, line, and its group for the rules. */
	private static final class Named {
		final String name;
		final String kind;
		final String file;
		final int line;
		boolean bare;           // printed bare by the generator: a type (TypeDecl) or a function
		final boolean variable; // a variable, constant or parameter
		final boolean event;

		Named(EObject o, String name, String file, int line) {
			this.name = name;
			this.kind = o.eClass().getName();
			this.file = file;
			this.line = line;
			this.bare = isA(o, "TypeDecl") || isA(o, "Function");
			this.variable = isA(o, "Variable");
			this.event = isA(o, "Event");
		}

		String where() {
			return kind + " " + name + " (" + file + ":" + line + ")";
		}
	}

	private static boolean isA(EObject o, String metaclass) {
		if (o.eClass().getName().equals(metaclass)) return true;
		for (org.eclipse.emf.ecore.EClass c : o.eClass().getEAllSuperTypes()) {
			if (c.getName().equals(metaclass)) return true;
		}
		return false;
	}

	private static void checkNames(List<Resource> resources, Report r, String selectedName) {
		// the objects referenced from the selected file, whose contents RC2Z translates
		java.util.Set<EObject> referenced = new java.util.HashSet<>();
		for (Resource res : resources) {
			if (!res.getURI().lastSegment().equals(selectedName)) continue;
			for (TreeIterator<EObject> it = res.getAllContents(); it.hasNext();) {
				referenced.addAll(it.next().eCrossReferences());
			}
		}
		List<Named> names = new ArrayList<>();
		for (Resource res : resources) {
			String file = res.getURI().lastSegment();
			for (TreeIterator<EObject> it = res.getAllContents(); it.hasNext();) {
				EObject o = it.next();
				EStructuralFeature f = o.eClass().getEStructuralFeature("name");
				if (!(f instanceof EAttribute) || f.isMany()) continue;
				Object value = o.eGet(f);
				if (!(value instanceof String) || ((String) value).isEmpty()) continue;
				Named n = new Named(o, (String) value, file, lineOf(o, f));
				// a function is printed (consts) only when it is defined in or called from the selected file; other
				// functions of library files are not printed (found 29 Nov 2026: function real of the Turtlebot
				// model's sequence_functions.rct, called only in a postcondition of another file)
				if (isA(o, "Function") && !referenced.contains(o) && !file.equals(selectedName)) n.bare = false;
				names.add(n);
			}
		}
		Map<String, Named> variables = new LinkedHashMap<>();
		Map<String, Named> events = new LinkedHashMap<>();
		for (Named n : names) {
			if (n.variable) variables.putIfAbsent(n.name, n);
			if (n.event) events.putIfAbsent(n.name, n);
		}
		Map<String, Boolean> reported = new HashMap<>();
		for (Named n : names) {
			String key = n.file + ":" + n.line + ":" + n.name;
			if (reported.containsKey(key)) continue;
			String why = ReservedNames.generatorName(n.name);                                   // rule (1)
			if (why == null) {                                                                   // rule (2)
				String sep = ReservedNames.separatorProblem(n.name);
				if (sep != null) why = "the separators of generated names: " + sep;
			}
			if (why == null && n.bare) {                                                         // rule (3)
				why = ReservedNames.bareReservedAs(n.name);
				if (why == null) {
					for (String p : ReservedNames.PREFIXES) {
						if (n.name.startsWith(p)) {
							why = "the generated names beginning with " + p;
							break;
						}
					}
				}
				if (why == null) {
					for (String s : ReservedNames.SUFFIXES) {
						Named e = n.name.endsWith(s) ? events.get(n.name.substring(0, n.name.length() - s.length())) : null;
						if (e != null) {
							why = "the channel " + n.name + " of " + e.where();
							break;
						}
					}
				}
			}
			if (why == null && n.variable) {                                                     // rule (4)
				for (String p : ReservedNames.VAR_PREFIXES) {
					Named v = n.name.startsWith(p) ? variables.get(n.name.substring(p.length())) : null;
					if (v != null) {
						why = "the channel " + n.name + "_<FQN> of " + v.where();
						break;
					}
				}
			}
			if (why != null) {
				reported.put(key, true);
				r.errors.add(new Problem("ERROR", n.file, n.line, "the name of " + n.kind + " " + n.name
					+ " clashes with " + why + "; please rename it in RoboTool (reserved names: docs/RESERVED_NAMES.md"
					+ " of the generator)"));
			}
		}
	}

	private static int lineOf(EObject o, EStructuralFeature f) {
		List<INode> nodes = NodeModelUtils.findNodesForFeature(o, f);
		if (!nodes.isEmpty()) return nodes.get(0).getStartLine();
		INode node = NodeModelUtils.findActualNodeFor(o);
		return node == null ? 0 : node.getStartLine();
	}
}
