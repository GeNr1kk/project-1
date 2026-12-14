"""Verify one isolated dedicated-server run and produce a non-sensitive summary."""
from pathlib import Path
from check_repairs import atlas
from load_report import analyse
import argparse
import gzip
import json
import re


def state(world):
    raw=atlas.read_nbt(gzip.decompress((world/"data/marches_economy.dat").read_bytes()))
    citizens=json.loads(raw["data"]["ledger"])["citizens"]
    players={}
    for uid,person in citizens.items():
        path=world/"playerdata"/(uid+".dat")
        if not path.exists():
            continue
        inv=atlas.read_nbt(gzip.decompress(path.read_bytes()))["Inventory"]
        players[uid]=({key:person.get(key) for key in ("coins","skill","hero","race","plots","founded","origin","oath","contracts")},
                      sorted((v["Slot"],v["id"],v.get("count",1),repr(v.get("components",{}))) for v in inv))
    return players


def check_restore(before,after,count):
    a,b=state(before),state(after)
    if len(a)<count or set(a)!=set(b):
        raise ValueError("Player set changed during restore")
    for player in a:
        if a[player]!=b[player]:
            diffs=[key for key in a[player][0] if a[player][0][key]!=b[player][0][key]]
            raise ValueError(("Restore mismatch",diffs,"inventory",a[player][1]!=b[player][1]))
    return len(a)


def report(run,count,scenario,warmup,duration):
    data=analyse(run/"trace.csv",run/"server.log",count,warmup,duration)
    messages=(run/"server.log").read_bytes().decode("utf8","replace")
    expected={"ProfilePilot"}|{"LabGuest"+str(i) for i in range(1,count)}
    joined=set(re.findall(r"\b(ProfilePilot|LabGuest\d+) joined the game",messages))
    if joined!=expected or data["scenario"]!=scenario:
        raise ValueError("Missing connections or wrong scenario")
    if "All dimensions are saved" not in messages:
        raise ValueError("No clean server shutdown")
    time=data["ticks"]
    data["timing_target"]=data["tps"]>=19.99 and time["mean_ms"]<=35 and time["p95_ms"]<=50
    data["full_window"]=warmup==600 and duration==1800
    fps=[int(v) for t,v in re.findall(r"LAB FPS (\d+) (\d+)",(run/"client.log").read_bytes().decode("utf8","replace"))
         if data["start_ms"]<=int(t)<data["end_ms"]]
    if fps:
        data["rendered_fps"]={"samples":len(fps),"min":min(fps),"mean":sum(fps)/len(fps),"max":max(fps)}
    data["automated_connections"]=len(joined)
    return data


if __name__=="__main__":
    args=argparse.ArgumentParser()
    args.add_argument("run",type=Path)
    args.add_argument("count",type=int,choices=(1,10,15))
    args.add_argument("scenario",choices=list("ABCDE"))
    args.add_argument("--warmup",type=int,default=600)
    args.add_argument("--duration",type=int,default=1800)
    args.add_argument("--restore",nargs=2,type=Path)
    a=args.parse_args()
    result=report(a.run,a.count,a.scenario,a.warmup,a.duration)
    if a.restore:
        result["restored"]=check_restore(*a.restore,a.count)
    (a.run/"summary.json").write_text(json.dumps(result,indent=2))
    print(result["scenario"],result["players"],result["ticks"],result["tps"])
