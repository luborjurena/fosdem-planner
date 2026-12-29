"""Generate campus route segments from the STIB-MIVB GTFS static ZIP."""
import csv, io, json, math, sys, zipfile
from collections import defaultdict, Counter
from pathlib import Path

feed = zipfile.ZipFile(sys.argv[1])
def rows(name):
    with feed.open(name+'.txt') as f:
        yield from csv.DictReader(io.TextIOWrapper(f, encoding='utf-8-sig'))

def distance(a,b):
    return math.hypot((a[0]-b[0])*111200, (a[1]-b[1])*70300)

def point(s):
    return s.rstrip('ABCDEFGHIJKLMNOPQRSTUVWXYZ').lstrip('0') or '0'

def near(loc):
    return distance(loc, (50.8131,4.3824)) <= 1450

stops = {r['stop_id']:(float(r['stop_lat']),float(r['stop_lon'])) for r in rows('stops')}
lines = {r['route_id']:(r['route_short_name'], r['route_type']=='3') for r in rows('routes') if r['route_type'] in ('0','3')}
shapes = defaultdict(list)
for r in rows('shapes'):
    shapes[r['shape_id']].append((int(r['shape_pt_sequence']),float(r['shape_pt_lat']),float(r['shape_pt_lon'])))
paths = {k:[(x,y) for _,x,y in sorted(v)] for k,v in shapes.items() if any(near((x,y)) for _,x,y in v)}
trips = {}
counts = Counter()
for r in rows('trips'):
    shape = r['shape_id']
    if shape in paths and r['route_id'] in lines:
        if not counts[shape]:
            trips[r['trip_id']] = (shape,lines[r['route_id']],r['trip_headsign'])
        counts[shape] += 1
calls = defaultdict(list)
for r in rows('stop_times'):
    if r['trip_id'] in trips:
        calls[r['trip_id']].append((int(r['stop_sequence']),r['stop_id']))
segments = defaultdict(dict)
for trip,(shape,(line,bus),head) in sorted(trips.items(),key=lambda t:counts[t[1][0]],reverse=True):
    path = paths[shape]
    ids = [s for _,s in sorted(calls[trip])]
    idx = 0
    for i,stop in enumerate(ids):
        if not near(stops[stop]): continue
        idx = min(range(idx,len(path)),key=lambda j:distance(path[j],stops[stop]))
        if distance(path[idx],stops[stop]) > 75: continue
        end = idx
        if i+1<len(ids):
            end = min(range(idx,len(path)),key=lambda j:distance(path[j],stops[ids[i+1]]))
        coords = [[round(x,6),round(y,6)] for x,y in path[idx:end+1]]
        options = segments[line+':'+point(stop)]
        options.setdefault(point(ids[-1]),[head,coords,bus])
out = Path('src/main/assets/vehicle-routes.json')
out.write_text(json.dumps(segments,separators=(',',':'),ensure_ascii=False))
print(len(segments),out.stat().st_size)
