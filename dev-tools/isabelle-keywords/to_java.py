#!/usr/bin/env python3
"""Turns the dump of KW_Dump.thy into the keyword lists of ReservedNames (29 Nov 2026).
usage: to_java.py <dir with outer_major.txt, outer_minor.txt, inner_gram.txt> <IsabelleKeywords.java>
Prints the inner-syntax identifiers, to be copied into ReservedNames.ISABELLE_INNER by hand.
Only identifiers ([A-Za-z][A-Za-z0-9_']*) are kept: a RoboChart name cannot be a symbol."""
import re, sys
d, out = sys.argv[1], sys.argv[2]
ident = lambda w: re.fullmatch(r"[A-Za-z][A-Za-z0-9_']*", w)
outer = sorted({w for f in ('outer_major.txt', 'outer_minor.txt') for w in open(d + '/' + f).read().split('\n') if ident(w)})
g = open(d + '/inner_gram.txt', encoding='utf-8', errors='replace').read()
g = re.sub('\x05\x06[^\x05]*\x05', '', g).replace('\x05\x06\x05', '')   # YXML markup
seg = re.sub(r'\s+', ' ', g[:g.find('productions:')].strip())[len('lexicon: '):].strip()
inner = sorted({w for w in seg[1:-1].split('" "') if ident(w)})
lines, cur = [], '\t\t'
for w in outer:
    t = '"%s", ' % w
    if len(cur) + len(t) > 116:
        lines.append(cur.rstrip()); cur = '\t\t'
    cur += t
lines.append(cur.rstrip().rstrip(','))
open(out, 'w').write('''package circus.robocalc.robochart.epsilon.isacircus.loader;

/**
 * The outer-syntax keywords (commands and minor keywords) of Isabelle2025-2 in the context of the generated HOL-CSP
 * theories (imports RC_HOL-CSP.RoboChart_Library, HOL.Real), identifiers only. GENERATED on 29 Nov 2026 by
 * dev-tools/isabelle-keywords/KW_Dump.thy and dev-tools/isabelle-keywords/to_java.py (%d names); do not edit by hand,
 * regenerate (docs/RESERVED_NAMES.md). Used by ReservedNames.
 */
final class IsabelleKeywords {
	private IsabelleKeywords() {}

	static final String[] OUTER = {
%s
	};
}
''' % (len(outer), '\n'.join(lines)))
print(len(outer), 'outer;', len(inner), 'inner:', ' '.join(inner))
