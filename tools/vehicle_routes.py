"""Generate campus route segments from the STIB-MIVB GTFS static ZIP."""
import datetime, csv, io, json, math, sys, zipfile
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

names = {r['stop_id']:r['stop_name'] for r in rows('stops')}
stops = {r['stop_id']:(float(r['stop_lat']),float(r['stop_lon'])) for r in rows('stops')}
lines = {r['route_id']:(r['route_short_name'], r['route_type']=='3') for r in rows('routes') if r['route_type'] in ('0','3')}
shapes = defaultdict(list)
for r in rows('shapes'):
    shapes[r['shape_id']].append((int(r['shape_pt_sequence']),float(r['shape_pt_lat']),float(r['shape_pt_lon'])))
paths = {k:[(x,y) for _,x,y in sorted(v)] for k,v in shapes.items() if any(near((x,y)) for _,x,y in v)}
def seconds(clock):
    h,m,s = map(int,clock.split(':'))
    return h*3600+m*60+s

# Include calendar exceptions and after-midnight departures on the service day.
days = defaultdict(set)
for row in rows('calendar'):
    date = datetime.datetime.strptime(row['start_date'],'%Y%m%d').date()
    while date.strftime('%Y%m%d') <= row['end_date']:
        if row[('monday','tuesday','wednesday','thursday','friday','saturday','sunday')[date.weekday()]] == '1':
            days[row['service_id']].add(date.strftime('%Y%m%d'))
        date += datetime.timedelta(days=1)
for row in rows('calendar_dates'):
    dates = days[row['service_id']]
    if row['exception_type']=='1': dates.add(row['date'])
    else: dates.discard(row['date'])

trips = {}
counts = Counter()
services = {}
for r in rows('trips'):
    shape = r['shape_id']
    if shape in paths and r['route_id'] in lines:
        if not counts[shape]:
            trips[r['trip_id']] = (shape,lines[r['route_id']],r['trip_headsign'])
        counts[shape] += 1
        services[r['trip_id']] = (r['service_id'],lines[r['route_id']][0],r['trip_headsign'])
calls = defaultdict(list)
last = defaultdict(dict)
for r in rows('stop_times'):
    trip,stop = r['trip_id'],r['stop_id']
    if trip in trips:
        calls[trip].append((int(r['stop_sequence']),stop,seconds(r['departure_time'])))
    if trip in services and near(stops[stop]) and r['pickup_type'] != '1':
        service,line,head = services[trip]
        time = seconds(r['departure_time'])
        if 19*3600 <= time < 28*3600:
            key = point(stop)+':'+line+':'+head
            last[service][key] = max(last[service].get(key,0),time)

evenings = defaultdict(dict)
for service, departures in last.items():
    for day in sorted(days[service]):
        for key,time in departures.items():
            evenings[day][key] = max(evenings[day].get(key,0),time)

segments = defaultdict(dict)
routes = {}
for trip,(shape,(line,bus),head) in sorted(trips.items(),key=lambda t:counts[t[1][0]],reverse=True):
    path = paths[shape]
    ordered = sorted(calls[trip])
    idx = 0
    stops_on_route = []
    for _,stop,time in ordered:
        idx = min(range(idx,len(path)),key=lambda j:distance(path[j],stops[stop]))
        stops_on_route.append([point(stop),names[stop],idx,time])
    for i,(_,stop,_) in enumerate(ordered):
        if not near(stops[stop]): continue
        if distance(path[stops_on_route[i][2]],stops[stop]) > 75: continue
        options = segments[line+':'+point(stop)]
        destination = stops_on_route[-1][0]
        if destination in options: continue
        options[destination] = [shape,i]
        routes[shape] = dict(head=head,bus=bus,stops=stops_on_route,
                             path=[[round(x,6),round(y,6)] for x,y in path])
assets = Path('src/main/assets')
for name,data in [('vehicle-routes',dict(segments=segments,routes=routes)),('last-departures',evenings)]:
    out = assets/(name+'.json')
    out.write_text(json.dumps(data,separators=(',',':'),ensure_ascii=False))
    print(name,out.stat().st_size)

colors = {r['route_short_name']:'#'+r['route_color'] for r in rows('routes') if len(r['route_color'])==6}
(assets/'line-colors.json').write_text(json.dumps(colors,sort_keys=True,indent=2)+'\n')
