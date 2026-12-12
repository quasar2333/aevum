"""在本目录下运行 python3 verify.py 复核这次录制的观测值。仅使用标准库。"""
from pathlib import Path
import csv
from itertools import groupby
root=Path(__file__).resolve().parent
def load(name):
    with (root/(name+".csv")).open(encoding="utf8") as f:
        return {int(a["tick"]):a for a in csv.DictReader(f)}
def equal(a,b):
    if a!=b: raise ValueError(f"{a!r} != {b!r}")
for name in ("vapor","rings"):
    records=load(name)
    def key(t):
        s=records[t]
        return (int(s["age"]),int(s["children"]),int(s["hash64"]))
    held=[key(t) for t in range(500,586)]
    equal(len(set(held)),1)
    front=[key(t) for t in sorted(records) if t<586]
    reverse=[key(t) for t in sorted(records) if t>=586]
    fwd=[k for k,_ in groupby(front)]
    rev=[k for k,_ in groupby(reverse)]
    equal([k[0] for k in fwd],list(range(1,len(fwd)+1)))
    equal(len(fwd),len(rev))
    for a,b in zip(fwd,reversed(rev)):equal(a,b)
    if name=="vapor":
        equal({int(s["screen_replay_frames"]) for s in records.values()},{0})
    print(name,"forward / reverse",len(fwd),len(rev),"held",held[0][:2],"child samples",sum(k[1] for k in fwd))
server=load("outside")
for t in range(501,1002):
    equal(int(server[t-1]["burn_ticks"])-int(server[t]["burn_ticks"]),1)
equal(len({server[t]["local_time"] for t in range(500,586)}),1)
for t,n in [(85,24),(503,0),(586,0),(1001,24),(1042,24)]:
    equal(int(server[t]["animals"]),n)
equal(int(server[586]["local_time"])-int(server[1001]["local_time"]),415)
changes=load("blocks")
def summary(t):
    return [int(changes[t][k]) for k in ("positions","different","unloaded","cuts")]
base=summary(503)
equal(base,summary(586))
equal(base,[base[0],base[0],0,0])
# The restoration period ends at tick 1023. From tick 1024 the city
# is live. Report subsequent changes by type, with the downtown control.
equal(summary(1001),[base[0],0,0,0])
if 1023 in changes:equal(summary(1023),[base[0],0,0,0])
for t in (1042,1236):
    equal(summary(t)[2:],[0,0])
    print("after play",t,"changed",summary(t)[1])
if (root/"after_play.csv").exists():
    from collections import Counter
    later=Counter()
    for row in csv.DictReader((root/"after_play.csv").open()):
        t=int(row["tick"]);later[t]+=int(row["count"])
        print(t,row["from_block"],"->",row["to_block"],row["count"])
    for t in [1042,1236]:equal(later[t],summary(t)[1])
if (root/"downtown.csv").exists():
    central=load("downtown")
    for t in (1001,1023,1042,1236):equal(int(central[t]["differences"]),0)
for t in (1001,1023):
    equal(int(load("animals")[t]["same_position_and_health"]),24)
for tick,s in load("volume").items():
    equal(int(s["samples"]),137**3)
    if tick in (1001,1023,1042,1236):equal(int(s["changed"]),0)
print("block positions",base[0],"remaining differences",summary(1001)[1])
print("outside furnace",[int(server[t]["burn_ticks"]) for t in (500,585,1001)])
print("animals",[(t,server[t]["animals"]) for t in (85,503,1001,1042,max(server))])
if (root/"animals.csv").exists():
    print("position & health",load("animals"))
health=load("health")
for t in [1001,1023,1236]:equal(int(health[t]["matching_health"]),24)
equal(int(server[1236]["animals"]),24)
post=list(csv.DictReader((root/"locations.csv").open()))
for row in post:
    equal((row["from_block"],row["to_block"]),("minecraft:grass_block","minecraft:dirt"))
    equal(max(abs(int(row["x"])),abs(int(row["z"])))>114,True)
equal(sum(row["tick"]=="1236" for row in post),summary(1236)[1])
cam=load("camera")
for t in range(35,1071):equal(int(cam[t]["subframes"]),3)
print("camera path",len(cam)*3,"frames")
