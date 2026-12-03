import java.io.File;
import java.nio.file.*;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.*;
import org.eclipse.emf.ecore.resource.*;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.*;
import org.eclipse.epsilon.emc.emf.*;
import org.eclipse.epsilon.eol.EolModule;
import org.eclipse.epsilon.egl.*;
import org.eclipse.epsilon.eol.execute.context.Variable;
import org.eclipse.xtext.resource.XtextResourceSet;
import circus.robocalc.robochart.textual.RoboChartStandaloneSetup;
import circus.robocalc.robochart.epsilon.isacircus.loader.ModelChecks;
import circus.robocalc.robochart.epsilon.isacircus.loader.RctLoader;
import circus.robocalc.robochart.epsilon.isacircus.m2t.GeneratorNotes;
import circus.robocalc.robochart.epsilon.isacircus.m2t.PartialOutput;

/**
 * Generates the HOL-CSP theory of a .rct without RoboTool: RctLoader (cross-file references resolved),
 * RC2Z.eol, then circusM2T_HOLCSP.egl, as the plugin does.
 * usage: GenAll <file.rct> <project root> <erules dir> <circus_metamodel.ecore> <out dir> <tag> [closure|all|single]
 *               [extra=<dir>] [rcpkg] [nocheck]
 * extra=<dir>: register every .ecore of <dir> in the global EPackage registry first (RoboTool registers all its
 * metamodels; PRISM, physmod, ... have classes with RoboChart's names). rcpkg: create the RC model with the
 * RoboChart package (as the plugin does since the fix); without it the model looks classes up in the global
 * registry (the plugin's behaviour before the fix).
 * closure (default): RctLoader with fallback; all: all source files of the project; single: the selected file
 * alone, without RctLoader (the plugin's former behaviour, to test the defensive check of RC2Z.eol).
 * Writes <out>/<base>_circus.model and <out>/HOLCSP_<base>_<tag>.thy (theory HOLCSP_<base>_<tag>); with
 * alltemplates also IsaCircus_enriched_<base>_<tag>.thy and the per-machine output (3 Dec 2026): HOLCSP_common_<base>_<tag>.thy
 * and, for each state machine m, HOLCSP_trans_core_<m>_<tag>.thy and HOLCSP_stm_core_<m>_<tag>.thy. A template that
 * fails writes its partial output (PartialOutput) and the exit code is 2; a failure of RC2Z stops as before.
 * Before the generation (29 Nov 2026, as the plugin): ModelChecks, RoboTool's checks of every loaded file (syntax,
 * linking, RoboChart validator) and the reserved names (docs/RESERVED_NAMES.md). Errors: printed as
 * "CHECK ERROR <file>:<line> <message>", nothing is generated, exit code 3; warnings: printed, the generation goes
 * on. A model that RctLoader cannot load (unresolved references) is checked alone, the errors printed, exit code 3.
 * nocheck: skip the checks (development tests only, e.g. the deliberately invalid op_param_assign).
 */
public class GenAll {
  public static void main(String[] a) throws Exception {
    com.google.inject.Injector inj = new RoboChartStandaloneSetup().createInjectorAndDoEMFRegistration();
    java.util.function.Supplier<ResourceSet> sets = () -> inj.getInstance(XtextResourceSet.class);
    RctLoader loader = new RctLoader(sets, false);
    java.util.List<String> opts = java.util.Arrays.asList(a).subList(Math.min(6, a.length), a.length);
    String modeArg = opts.contains("all") ? "all" : opts.contains("single") ? "single" : "closure";
    for (String o : opts) if (o.startsWith("extra=")) {
      ResourceSet ers = new ResourceSetImpl();
      ers.getResourceFactoryRegistry().getExtensionToFactoryMap().put("ecore", new EcoreResourceFactoryImpl());
      for (File e : new File(o.substring(6)).listFiles()) if (e.getName().endsWith(".ecore")) {
        EPackage ep = (EPackage) ers.getResource(URI.createFileURI(e.getAbsolutePath()), true).getContents().get(0);
        if (!EPackage.Registry.INSTANCE.containsKey(ep.getNsURI())) {
          EPackage.Registry.INSTANCE.put(ep.getNsURI(), ep);
          System.out.println("registered extra metamodel " + ep.getNsURI() + " (" + e.getName() + ")");
        }
      }
    }
    File rct = new File(a[0]).getAbsoluteFile();
    Resource selected;
    if (modeArg.equals("single")) {
      XtextResourceSet rs = inj.getInstance(XtextResourceSet.class);
      Resource r = rs.getResource(URI.createFileURI(rct.getPath()), true);
      org.eclipse.emf.ecore.util.EcoreUtil.resolveAll(rs);
      ResourceSet alone = new ResourceSetImpl();
      selected = new org.eclipse.emf.ecore.resource.impl.ResourceImpl(URI.createURI("memory:/" + rct.getName()));
      alone.getResources().add(selected);
      selected.getContents().addAll(r.getContents());
      System.out.println("single: " + rct.getName() + " alone");
      if (!opts.contains("nocheck")) checkOrExit(ModelChecks.checkAlone(sets, rct, new File(a[1])));
    } else {
      RctLoader.Result lr;
      try {
        lr = loader.load(rct, new File(a[1]), modeArg.equals("all") ? RctLoader.Mode.ALL : RctLoader.Mode.CLOSURE);
      } catch (RctLoader.LoadException e) {
        System.out.println("CHECK ERROR loading: " + e.getMessage().replace("\n", " "));
        if (!opts.contains("nocheck")) checkOrExit(ModelChecks.checkAlone(sets, rct, new File(a[1])));
        throw e;
      }
      for (String l : lr.log) if (!l.startsWith("reference ")) System.out.println(l);
      for (String w : lr.warnings) System.out.println("WARNING " + w);
      if (opts.contains("nocheck")) {
        System.out.println("CHECK skipped (nocheck)");
      } else {
        checkOrExit(ModelChecks.check(sets, lr.loadedFiles, new File(a[1]), rct));
      }
      selected = lr.resource;
    }
    String base = rct.getName().replace(".rct", "");

    ResourceSet mrs = new ResourceSetImpl();
    mrs.getResourceFactoryRegistry().getExtensionToFactoryMap().put("ecore", new EcoreResourceFactoryImpl());
    EPackage pkg = (EPackage) mrs.getResource(URI.createFileURI(new File(a[3]).getAbsolutePath()), true).getContents().get(0);
    EPackage.Registry.INSTANCE.put(pkg.getNsURI(), pkg);
    Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap().put("model", new XMIResourceFactoryImpl());

    InMemoryEmfModel rc;
    if (opts.contains("rcpkg")) {
      rc = new InMemoryEmfModel("RC", selected,
        EPackage.Registry.INSTANCE.getEPackage("http://www.robocalc.circus/RoboChart"));
      System.out.println("RC model with the RoboChart package");
    } else {
      rc = new InMemoryEmfModel("RC", selected);
      System.out.println("RC model without packages (classes looked up in the global registry)");
    }
    rc.setModelFileUri(URI.createFileURI(rct.getPath())); // RC2Z.eol reads RC.modelFile for the base name
    File out = new File(a[4]); out.mkdirs();
    String zPath = new File(out, base + "_circus.model").getAbsolutePath();
    EmfModel z = new EmfModel();
    z.setName("Z"); z.setMetamodelUri(pkg.getNsURI()); z.setModelFile(zPath);
    z.setReadOnLoad(false); z.setStoredOnDisposal(true); z.setCachingEnabled(false); z.load();
    EolModule eol = new EolModule();
    if (!eol.parse(new File(a[2], "RC2Z.eol"))) { System.out.println(eol.getParseProblems()); System.exit(1); }
    eol.getContext().getModelRepository().addModel(rc);
    eol.getContext().getModelRepository().addModel(z);
    eol.getContext().setOutputStream(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
    eol.execute();
    // warnings of RC2Z (GeneratorNotes, 16 Nov 2026): printed, the generation goes on
    for (String n : GeneratorNotes.collect(z)) System.out.println("GENERATOR WARNING: " + n);
    z.dispose();

    EmfModel zr = new EmfModel();
    zr.setName("Z"); zr.setMetamodelUri(pkg.getNsURI()); zr.setModelFile(zPath); zr.setReadOnLoad(true); zr.setStoredOnDisposal(false); zr.load();
    System.out.println("wrote " + zPath);
    // The templates of CircusM2T.egx on the same Z model, each caught on its own (16 Nov 2026, as the plugin:
    // PartialOutput): a template that throws writes the text generated so far, with INCOMPLETE at the beginning
    // and GENERATOR ERROR at the end, and the next template still runs. Without alltemplates only HOL-CSP.
    // Per-machine output (3 Dec 2026, decisions of Fang of 2 and 3 Dec 2026): with alltemplates, after the full
    // HOL-CSP and IsaCircus, the common theory of the model and, for each state machine (the owners of the node
    // identifier types, attribute owner of Para set by RC2Z.eol), its Trans core and its stm core, as the rules of
    // CircusM2T.egx. The Trans core of the whole model (circusM2T_HOLCSP_trans_core.egl alone) is no longer generated;
    // the template stays as the printing code of the per-machine Trans core.
    // operation definitions ("operation <FQN>") get a Trans core too (their Transc paragraphs), no stm core
    java.util.List<String> machines = new java.util.ArrayList<>(), transCoreUnits = new java.util.ArrayList<>();
    for (Object o : zr.getAllOfType("FreePara")) {
      EObject fp = (EObject) o;
      Object ow = fp.eGet(fp.eClass().getEStructuralFeature("owner"));
      if (!(ow instanceof String) || ((String) ow).isEmpty() || transCoreUnits.contains(ow)) continue;
      String s = (String) ow;
      if (!s.contains(" ")) { machines.add(s); transCoreUnits.add(s); }
      else if (s.startsWith("operation ")) transCoreUnits.add(s);
    }
    java.util.List<String[]> templates = new java.util.ArrayList<>();
    templates.add(new String[] { "circusM2T_HOLCSP.egl", "HOLCSP_" + base, null });
    templates.add(new String[] { "circusM2T.egl", "IsaCircus_enriched_" + base, null });
    if (!transCoreUnits.isEmpty()) templates.add(new String[] { "circusM2T_HOLCSP_common.egl", "HOLCSP_common_" + base, null });
    for (String m : transCoreUnits) {
      templates.add(new String[] { "circusM2T_HOLCSP_machine_trans_core.egl",
          "HOLCSP_trans_core_" + m.replaceFirst("^operation ", ""), m });
      if (machines.contains(m)) templates.add(new String[] { "circusM2T_HOLCSP_stm_core.egl", "HOLCSP_stm_core_" + m, m });
    }
    int failed = 0;
    for (String[] t : templates) {
      if (!t[0].equals("circusM2T_HOLCSP.egl") && !opts.contains("alltemplates")) continue;
      EglTemplateFactoryModuleAdapter m2 = new EglTemplateFactoryModuleAdapter(new EglTemplateFactory());
      if (!m2.parse(new File(a[2], t[0]))) { System.out.println(m2.getParseProblems()); System.exit(1); }
      m2.getContext().getModelRepository().addModel(zr);
      m2.getContext().getFrameStack().put(Variable.createReadOnlyVariable("z", zr.getAllOfType("Spec").iterator().next()));
      m2.getContext().getFrameStack().put(Variable.createReadOnlyVariable("baseName", base));
      m2.getContext().getFrameStack().put(Variable.createReadOnlyVariable("ts", a[5]));
      if (t[2] != null) m2.getContext().getFrameStack().put(Variable.createReadOnlyVariable("machine", t[2]));
      m2.getContext().setOutputStream(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
      Path f = new File(out, t[1] + "_" + a[5] + ".thy").toPath();
      String text;
      try {
        text = m2.execute().toString();
        System.out.println("wrote " + f);
      } catch (Exception e) {
        PartialOutput.Recovered r = PartialOutput.recover(m2.getContext(), t[0], f.toString(), e);
        text = r.text;
        failed++;
        System.out.println("INCOMPLETE " + f + ": " + r.failure);
      }
      Files.writeString(f, text);
    }
    if (failed > 0) System.exit(2);
  }

  /** Prints the problems of the checks; with errors, stops with exit code 3 before anything is generated. */
  static void checkOrExit(ModelChecks.Report r) {
    for (ModelChecks.Problem p : r.errors) System.out.println("CHECK " + p);
    for (ModelChecks.Problem p : r.warnings) System.out.println("CHECK " + p);
    if (r.hasErrors()) {
      System.out.println("CHECK REFUSED: " + r.errors.size() + " error(s) in " + String.join(" ", r.checkedFiles)
        + "; nothing generated (fix the model in RoboTool; nocheck skips the checks)");
      System.exit(3);
    }
    System.out.println("CHECK OK (" + String.join(" ", r.checkedFiles) + "; " + r.warnings.size() + " warning(s))");
  }
}
