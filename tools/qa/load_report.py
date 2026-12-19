"""Summarize the timed section of a CapitalTour recording. No raw log lines are exported."""
import argparse
import csv
import json
import math
import re
from pathlib import Path
from statistics import mean


def summary(values):
    seq = sorted(values)
    if not seq:
        return None
    def pct(p):
        return round(seq[math.ceil(len(seq)*p/100)-1]/1e6,4)
    return dict(n=len(seq), mean_ms=round(mean(seq)/1e6,4), p95_ms=pct(95),
                p99_ms=pct(99), max_ms=pct(100), over50=sum(x>50_000_000 for x in seq))


def analyse(trace, log, count, warmup, duration, partial=False):
    if count<1 or warmup<0 or duration<=0:
        raise ValueError("Invalid player count or time window")
    messages = log.read_bytes().decode("utf8","replace")
    markers = re.findall(r"LAB START (\d+) (\d+)",messages)
    if len(markers)!=1 or "LAB FAILED" in messages or "LAB INTERRUPTED" in messages:
        raise ValueError("Need one uninterrupted tour")
    start, epoch = map(int,markers[0])
    with trace.open(encoding="ascii",newline="") as f:
        data = []
        for row in csv.DictReader(f):
            if partial and None in row.values():
                break
            data.append({k:int(v) for k,v in row.items()})
    rows = [r for r in data if r["tick"]>=start]
    if not rows or rows[0]["tick"]!=start:
        raise ValueError("Missing start tick")
    stops = re.findall(r"LAB COMPLETE (\d+) (\d+)",messages)
    # LAB START is printed before the first teleport, the trace timestamp after it.
    # Align the two clocks at completion, where the driver performs no teleport.
    origin = rows[0]["elapsed_ns"]
    if len(stops)==1:
        end_tick,end_ms=map(int,stops[0])
        finish=next(r for r in rows if r["tick"]==end_tick)
        origin=finish["elapsed_ns"]-(end_ms-epoch)*1_000_000
    lo = origin+warmup*10**9
    hi = lo+duration*10**9
    run = [r for r in rows if lo<=r["elapsed_ns"]<hi]
    if len(run)<2:
        raise ValueError("No measurement yet")
    if any(b["tick"]!=a["tick"]+1 or b["elapsed_ns"]<=a["elapsed_ns"]
           for a,b in zip(rows,rows[1:])):
        raise ValueError("Missing ticks or non-monotone clock")
    if any(r["players"]!=count for r in rows if r["elapsed_ns"]<hi):
        raise ValueError("Unexpected concurrent player count")
    complete = (len(stops)==1 and rows[-1]["elapsed_ns"]>=hi
                and int(stops[0][0])>=run[-1]["tick"] and int(stops[0][1])>=epoch+(warmup+duration)*1000)
    if not complete and not partial:
        raise ValueError("Incomplete measurement")
    first,last = run[0]["tick"],run[-1]["tick"]
    steps = [(int(t),int(i),int(phase),int(n)) for t,i,phase,n in
             re.findall(r"LAB STEP (\d+) (\d+) (\d+) (\d+)",messages) if first<=int(t)<=last]
    if steps!=[(t,((t-start)//400)%6,(t-start)%400,count)
               for t in range(first,last+1) if (t-start)%80==0]:
        raise ValueError("Route differs from CapitalTour")
    actions=re.findall(r"^LAB ACTION ([ABCDE]) (\d+) (\d+) (\d+) (\d+)",messages,re.M)
    scenarios={a[0] for a in actions}
    if len(scenarios)>1:
        raise ValueError("Multiple scenarios in this log")
    scenario=next(iter(scenarios),"A")
    if actions and len(actions)!=len(re.findall(r"^LAB STEP ",messages,re.M)):
        raise ValueError("Missing action records")
    totals=dict(zip(("trades","refusals","waves","hits"),map(int,actions[-1][1:]))) if actions else {}
    saves=[int(cost) for t,cost in re.findall(r"LAB SAVE (\d+) (\d+)",messages) if first<=int(t)<=last]
    trips=[int(x) for x in re.findall(r"LAB TRIPS (\d+)",messages)]
    tps = round((len(run)-1)*1e9/(run[-1]["elapsed_ns"]-run[0]["elapsed_ns"]),3)
    # NeoForge records the vanilla tick before Post; body includes Marches and the test driver.
    phases = ("marches","economy","scenery","atlas","housing","mill","residents","duties","actors")
    stats = {name:summary([r[name+"_ns"] for r in run if r[name+"_ns"]]) for name in phases}
    groups = {}
    for r in run:
        group = ("economy+100" if r["tick"]%100==0 else "economy+20") if r["economy_ns"] else (
            "100" if r["tick"]%100==0 else "20" if r["tick"]%20==0 else "other")
        groups.setdefault(group,[]).append(r["body_ns"])
    peak = sorted(run,key=lambda r:-r["body_ns"])[:10]
    return dict(complete=complete,scenario=scenario,all_actions=totals,save=summary(saves),
                active_trips=[min(trips),max(trips)] if trips else None, players=count, warmup_s=warmup, duration_s=duration,
                start_ms=epoch+warmup*1000,end_ms=epoch+duration*1000+warmup*1000,
                first=first,last=last,tps=tps,menu_opens=0 if scenario in ("C","D") else count*sum(phase in (80,240) for _,_,phase,_ in steps),
                chunks=[min(r["chunks"] for r in run),max(r["chunks"] for r in run)],
                max_planned_actors=max(r["actors"] for r in run),
                ticks=summary([r["body_ns"] for r in run]),stages=stats,
                coincidence={k:summary(v) for k,v in groups.items()},slowest=peak)


if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("trace",type=Path)
    p.add_argument("log",type=Path)
    p.add_argument("--players",type=int,required=True)
    p.add_argument("--warmup",type=int,default=600)
    p.add_argument("--duration",type=int,default=1800)
    p.add_argument("--partial",action="store_true")
    a=p.parse_args()
    print(json.dumps(analyse(a.trace,a.log,a.players,a.warmup,a.duration,a.partial),indent=2))
