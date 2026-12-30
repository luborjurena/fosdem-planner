"""Generate offline vectors and walking distances from OSM XML exports around Solbosch.
Pass one or more .osm files covering 4.368,50.807,4.393,50.820.
Derived data © OpenStreetMap contributors, ODbL 1.0.
"""
import heapq
import json
import math
import re
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict
from pathlib import Path

assets = Path('src/main/assets')
nodes, ways = {}, {}
for file in sys.argv[1:]:
    root = ET.parse(file)
    for n in root.findall('node'):
        nodes[n.get('id')] = (float(n.get('lat')), float(n.get('lon')))
    for w in root.findall('way'):
        ways[w.get('id')] = w

def distance(a, b):
    return math.hypot((a[0]-b[0])*111200, (a[1]-b[1])*70300)

layers = defaultdict(list)
graph = defaultdict(list)
for way in ways.values():
    tags = {t.get('k'): t.get('v') for t in way.findall('tag')}
    ids = [n.get('ref') for n in way.findall('nd')]
    road = tags.get('highway')
    if road:
        kind = 'walk' if road in ('footway','pedestrian','steps','path','cycleway') else 'road'
        if tags.get('access') not in ('private','no') and tags.get('foot') != 'no' and road not in ('motorway','construction','cycleway'):
            for a,b in zip(ids,ids[1:]):
                length = distance(nodes[a],nodes[b])
                graph[a].append((length,b))
                graph[b].append((length,a))
    elif 'building' in tags:
        kind = 'building'
    elif tags.get('natural') == 'water':
        kind = 'water'
    elif tags.get('leisure') in ('park','garden','pitch') or tags.get('landuse') in ('grass','forest','meadow'):
        kind = 'green'
    else:
        continue
    if len(ids) < 2 or not any(50.807 <= nodes[i][0] <= 50.820 and 4.368 <= nodes[i][1] <= 4.393 for i in ids):
        continue
    layers[kind].append([[round(x,6),round(y,6)] for x,y in map(nodes.get,ids)])
(assets/'campus.js').write_text('// © OpenStreetMap contributors · ODbL 1.0\nconst offlineCampus = '+json.dumps(layers,separators=(',',':'))+';\n')

# Connect each building centre to the nearby points on the campus walking network.
raw = (assets/'map.js').read_text().split('const buildings = ')[1].split(';')[0]
buildings = json.loads(re.sub(r'(\w+):',r'"\1":',raw))
links = {}
for name, outline in buildings.items():
    center = tuple((min(axis)+max(axis))/2 for axis in zip(*outline[0]))
    choices = sorted((distance(center,nodes[i]),i) for i in graph)
    links[name] = [(d,i) for d,i in choices if d <= choices[0][0]+28]

matrix = {}
for name,starts in links.items():
    queue = list(starts)
    seen = {}
    while queue:
        cost,node = heapq.heappop(queue)
        if node in seen: continue
        seen[node] = cost
        for length,neighbor in graph[node]:
            if neighbor not in seen:
                heapq.heappush(queue,(cost+length,neighbor))
    matrix[name] = {other:round(min(seen[n]+d for d,n in targets if n in seen))
                    for other,targets in links.items() if name!=other}
(assets/'walks.json').write_text(json.dumps(matrix,indent=2)+'\n')
