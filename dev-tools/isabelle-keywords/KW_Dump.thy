theory KW_Dump
  imports "RC_HOL-CSP.RoboChart_Library" HOL.Real
begin
ML \<open>
  val ctxt = @{context};
  val kws = Thy_Header.get_keywords' ctxt;
  val major = Scan.dest_lexicon (Keyword.major_keywords kws);
  val minor = Scan.dest_lexicon (Keyword.minor_keywords kws);
  val buf = Unsynchronized.ref ([] : string list);
  val _ = Unsynchronized.setmp Private_Output.writeln_fn (fn ss => buf := !buf @ ss)
            (fn () => Syntax.print_gram (Proof_Context.syntax_of ctxt)) ();
  val gram = implode (!buf);
  val _ = File.write (Path.explode "OUT_DIR/outer_major.txt") (cat_lines (sort_strings major));
  val _ = File.write (Path.explode "OUT_DIR/outer_minor.txt") (cat_lines (sort_strings minor));
  val _ = File.write (Path.explode "OUT_DIR/inner_gram.txt") gram;
\<close>
end
