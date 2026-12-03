#!/bin/bash
# usage: isabelle-run.sh <log> <timeout s> <command...>; runs the command under setsid timeout, follows all descendants
# through the parent chain every 3 s and records pid/ppid/pgid/lstart/args in <log>.procs.
# At the end (normal end or timeout) every recorded process still alive with its recorded start time is ours; its
# process group is stopped (kill -- -PGID) only if EVERY member of the group is a recorded process with its recorded
# start time (never stop processes by name or start date: Isabelle sessions of the user, of jEdit or of RoboTool's
# "isabelle server" may run at the same time); otherwise the group is left alone and reported. Afterwards any
# recorded process still alive is reported as LEFTOVER. Memory guard: if MemAvailable < MEMMIN MB (default 2500) while
# the command runs, the same stop is made at once (MEMGUARD in <log>.procs). A CLOCKJUMP line means the machine was
# suspended during the run; then the run time and a DEADLINE stop are not meaningful.
log=$1; t=$2; shift 2
setsid --wait timeout $t "$@" > "$log" 2>&1 < /dev/null &
pid=$!
t0=$(date +%s)
last=$t0
sleep 1; echo "ROOT pid=$pid pgid=$(ps -o pgid= -p $pid | tr -d ' ') start=$(date -u +%FT%TZ)" > "$log.procs"
declare -A seen pg
peak=0
stopall() {
unset groups; declare -A groups
for c in "${!seen[@]}"; do
  st=$(ps -o lstart= -p $c 2>/dev/null)
  [ -n "$st" ] && [ "$st" = "${seen[$c]}" ] && groups[${pg[$c]}]=1
done
for g in "${!groups[@]}"; do
  ok=1
  for m in $(ps -o pid= -g $g 2>/dev/null); do
    mst=$(ps -o lstart= -p $m 2>/dev/null)
    [ -z "$mst" ] && continue
    if [ -z "${seen[$m]}" ] || [ "${seen[$m]}" != "$mst" ]; then ok=0; fi
  done
  if [ $ok = 1 ]; then
    ps -o pid=,ppid=,pgid=,lstart=,args= -g $g 2>/dev/null | cut -c1-200 | sed 's/^/STOPPING /' >> "$log.procs"
    kill -- -$g 2>/dev/null && echo "STOPPED pgid=$g" >> "$log.procs"
  else
    echo "NOT STOPPED pgid=$g (a member is not a recorded process)" >> "$log.procs"
  fi
done
}
desc() { local p=$1; for c in $(ps -o pid= --ppid $p 2>/dev/null); do echo $c; desc $c; done; }
while kill -0 $pid 2>/dev/null; do
  for c in $(desc $pid); do
    if [ -z "${seen[$c]}" ]; then
      st=$(ps -o lstart= -p $c 2>/dev/null); g=$(ps -o pgid= -p $c 2>/dev/null | tr -d ' ')
      [ -z "$st" ] && continue
      seen[$c]="$st"; pg[$c]=$g
      ps -o pid=,ppid=,pgid=,lstart=,args= -p $c 2>/dev/null | cut -c1-200 >> "$log.procs"
    fi
  done
  rss=0; for c in "${!seen[@]}"; do r=$(ps -o rss= -p $c 2>/dev/null); [ -n "$r" ] && rss=$((rss+r)); done; [ $rss -gt $peak ] && peak=$rss
  avail=$(awk '/MemAvailable/{print int($2/1024)}' /proc/meminfo)
  if [ "$avail" -lt "${MEMMIN:-2500}" ]; then echo "MEMGUARD MemAvailable=${avail}MB < ${MEMMIN:-2500}MB $(date -u +%FT%TZ)" >> "$log.procs"; stopall; kill -- -$(ps -o pgid= -p $pid | tr -d ' ') 2>/dev/null; fi
  if [ $(( $(date +%s) - t0 )) -ge $(( t + 20 )) ]; then echo "DEADLINE ${t}s passed $(date -u +%FT%TZ)" >> "$log.procs"; stopall; kill -- -$(ps -o pgid= -p $pid | tr -d ' ') 2>/dev/null; kill -KILL -- -$(ps -o pgid= -p $pid | tr -d ' ') 2>/dev/null; fi
  # the loop wakes every 3 s; a gap of more than 60 s means the machine was suspended (found 2 Dec 2026: timeout and
  # the deadline count wall-clock time, so a suspend counts as run time and the run is stopped right after resume)
  now=$(date +%s); [ $(( now - last )) -gt 60 ] && echo "CLOCKJUMP $(( now - last ))s before $(date -u +%FT%TZ) (system suspended?)" >> "$log.procs"; last=$now
  sleep 3
done
wait $pid; rc=$?
echo "END rc=$rc $(date -u +%FT%TZ) peakRSS=$((peak/1024))MB" >> "$log.procs"
stopall
sleep 3
for c in "${!seen[@]}"; do
  st=$(ps -o lstart= -p $c 2>/dev/null)
  [ -n "$st" ] && [ "$st" = "${seen[$c]}" ] && echo "LEFTOVER $(ps -o pid=,ppid=,pgid=,lstart=,args= -p $c | cut -c1-200)" >> "$log.procs"
done
echo "rc=$rc"
