"""Generate offline vectors and walking distances from OSM XML exports around Solbosch.
Pass one or more .osm files covering 4.368,50.807,4.393,50.820.
Derived data © OpenStreetMap contributors, ODbL 1.0.
"""
import heapq
import json
import math
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / 'src/main/assets'
CREDIT = '// © OpenStreetMap contributors · ODbL 1.0\n'
BOUNDS = dict(south=50.807, north=50.820, west=4.368, east=4.393)

# STIB GTFS (2026-12-21). The same points define the map markers and walk targets.
STOPS = [
    ('ULB', 'ULB', 50.81389, 4.38446),
    ('JEANNE', 'Jeanne', 50.81539, 4.38365),
    ('SOLBOSCH', 'Solbosch', 50.81067, 4.38585),
    ('BUYL', 'Buyl', 50.81820, 4.37960),
    ('CAMBRE', 'Cambre-Étoile', 50.81643, 4.37689),
    ('LEGRAND', 'Legrand', 50.81602, 4.37164),
    ('IXELLES', 'Cimetière d’Ixelles', 50.81599, 4.39064),
]
# WaitingTimes point IDs. The next stop identifies each direction.
BUYL_PLATFORMS = [
    ('2351', 'Buyl → Géo Bernier', 50.818914, 4.378791),
    ('3480', 'Buyl → Roffiaen', 50.819024, 4.380329),
    ('3481', 'Buyl → Cambre-Étoile', 50.817420, 4.378614),
    ('2397', 'Buyl → ULB', 50.817442, 4.380672),
]

# Reviewed OSM nodes on the FOSDEM outlines. Use one point per adjacent
# door group, omitting emergency exits, shops and internal auditorium doors.
ENTRANCE_IDS = {
    'AW': [619875460, 11401972759],
    'AY': [1028862919, 11401972766],
    'AZ': [5639405678],
    'B': [11401999682],
    'F': [1028862529, 5387449486, 5639405674, 11401972761, 11401972762],
    'H': [4664238004],  # Upper entrance opposite Janson. H1/H2 are below.
    'J': [242935270, 2465448070, 3979964559, 4664238002, 4664238006],
    'K': [4554039246, 11581597274, 3979964565],
    'U': [4121767698, 4121767699, 4121767700, 4121767701, 5639414582, 5639414591, 5639414593],
}


# ULB Solbosch map, “Portes” layer (2027-01-01). OSM only tags a side
# entrance opposite Janson. Add the two lower doors identified by ULB.
# https://umap.openstreetmap.fr/fr/datalayer/228397/b06ce917-5dbc-47b5-9e15-56ea5affeb00/
# Each door has a pavement approach and an approach from Avenue Paul Héger.
ULB_DOORS = {
    'H1': ((50.812592, 4.379865), 'H1-pavement', '6257026869'),
    'H2': ((50.812850, 4.380804), '8887777390', '7169538569'),
}


def tags(element):
    return {tag.get('k'): tag.get('v') for tag in element.findall('tag')}


def read_osm(files):
    nodes, ways, doors = {}, {}, {}
    for file in files:
        root = ET.parse(file)
        for node in root.findall('node'):
            key = node.get('id')
            nodes[key] = (float(node.get('lat')), float(node.get('lon')))
            if node.find("tag[@k='entrance']") is not None:
                doors[key] = tags(node)
        for way in root.findall('way'):
            ways[way.get('id')] = way
    return nodes, ways.values(), doors


def distance(a, b):
    return math.hypot((a[0] - b[0]) * 111200, (a[1] - b[1]) * 70300)


def walkable(properties):
    road = properties.get('highway')
    if not road or road in ('motorway', 'motorway_link', 'construction', 'proposed'):
        return False
    # Mode-specific foot access overrides general restrictions on campus.
    foot = properties.get('foot')
    if foot in ('yes', 'designated', 'permissive'):
        return True
    return (foot not in ('no', 'private') and road != 'cycleway'
            and properties.get('access') not in ('private', 'no'))


def map_layer(properties):
    road = properties.get('highway')
    if road:
        return 'walk' if road in ('footway', 'pedestrian', 'steps', 'path', 'cycleway') else 'road'
    if 'building' in properties:
        return 'building'
    if properties.get('natural') == 'water':
        return 'water'
    if (properties.get('leisure') in ('park', 'garden', 'pitch')
            or properties.get('landuse') in ('grass', 'forest', 'meadow')):
        return 'green'
    return None


def in_bounds(point):
    lat, lng = point
    return BOUNDS['south'] <= lat <= BOUNDS['north'] and BOUNDS['west'] <= lng <= BOUNDS['east']


def build_map(nodes, ways):
    layers = defaultdict(list)
    graph = defaultdict(list)
    for way in ways:
        properties = tags(way)
        layer = map_layer(properties)
        if not layer:
            continue
        ids = [node.get('ref') for node in way.findall('nd')]
        if walkable(properties):
            for a, b in zip(ids, ids[1:]):
                length = distance(nodes[a], nodes[b])
                graph[a].append((length, b))
                graph[b].append((length, a))
        if len(ids) >= 2 and any(in_bounds(nodes[i]) for i in ids):
            layers[layer].append([[round(x, 6), round(y, 6)] for x, y in map(nodes.get, ids)])
    return layers, graph


def split_h1_pavement(nodes, graph):
    # H1 faces the middle of a 66 m OSM segment. Split it at the closest
    # point so a user beside the door need not walk to one end and back.
    a, b = '619875386', '8887777388'
    point, vertex, _ = ULB_DOORS['H1']
    length = distance(nodes[a], nodes[b])
    t = (distance(nodes[a], point)**2 + length**2 - distance(nodes[b], point)**2) / (2 * length**2)
    if not 0 < t < 1:
        raise ValueError('Review the H1 pavement segment')
    nodes[vertex] = tuple(x + t * (y - x) for x, y in zip(nodes[a], nodes[b]))
    for end, other in [(a, b), (b, a)]:
        graph[end].remove((length, other))
        gap = distance(nodes[end], nodes[vertex])
        graph[end].append((gap, vertex))
        graph[vertex].append((gap, end))


def target_links(nodes, graph, doors):
    entrances = []
    links = {}
    for building, ids in ENTRANCE_IDS.items():
        links[building] = []
        for node in map(str, ids):
            door = doors.get(node, {})
            if door.get('entrance') not in ('main', 'yes') or door.get('access') in ('private', 'no'):
                raise ValueError(f'Review entrance {node} for {building}')
            point = nodes[node]
            gap, vertex = (0, node) if node in graph else min((distance(point, nodes[i]), i) for i in graph)
            if gap > 15:
                raise ValueError(f'No nearby walking path for entrance {node}')
            links[building].append((gap, vertex))
            entrances.append(dict(building=building, position=point, main=door['entrance'] == 'main',
                                  ref=door.get('ref', building).upper(), level=door.get('level'),
                                  wheelchair=door.get('wheelchair')))

    # H1/H2 are door names, not floor numbers. Keep the unnumbered
    # Janson-side entrance distinct without guessing its floor number.
    for entrance in entrances:
        if entrance['building'] == 'H':
            entrance.update(ref='H · J', side='Upper level facing Janson')

    for ref, (point, pavement, avenue) in ULB_DOORS.items():
        for vertex in (pavement, avenue):
            if vertex not in graph or distance(point, nodes[vertex]) > 15:
                raise ValueError(f'Review the walking approach to {ref}')
            links['H'].append((distance(point, nodes[vertex]), vertex))
        entrances.append(dict(building='H', position=point, ref=ref, source='ULB Solbosch', level='1', side='Avenue Paul Héger'))

    for name, _, lat, lng in STOPS + BUYL_PLATFORMS:
        choices = [(distance((lat, lng), nodes[i]), i) for i in graph]
        limit = min(choices)[0] + 10
        links[name] = [(d, i) for d, i in choices if d <= limit]
    return entrances, links


def shortest_distances(graph, starts):
    """Multi-source Dijkstra, including the walk from each door to the path."""
    queue = list(starts)
    heapq.heapify(queue)
    seen = {}
    while queue:
        cost, node = heapq.heappop(queue)
        if node in seen:
            continue
        seen[node] = cost
        for length, neighbor in graph[node]:
            if neighbor not in seen:
                heapq.heappush(queue, (cost + length, neighbor))
    return seen


def walking_data(nodes, graph, doors):
    split_h1_pavement(nodes, graph)
    entrances, links = target_links(nodes, graph, doors)
    distances = {name: shortest_distances(graph, starts) for name, starts in links.items()}
    connected = set.intersection(*(set(table) for table in distances.values()))
    if not connected:
        raise ValueError('Walking network does not connect all campus destinations')

    matrix = {}
    for name in ENTRANCE_IDS:
        seen = distances[name]
        matrix[name] = {
            other: round(min(seen[n] + d for d, n in links[other] if n in seen))
            for other in ENTRANCE_IDS if name != other
        }

    # The target order determines the columns following latitude and longitude.
    indices = {node: i for i, node in enumerate(sorted(connected))}
    vertices = [[*nodes[node], *(round(table[node]) for table in distances.values())]
                for node in indices]
    edges = [[indices[a], indices[b]] for a in indices for _, b in graph[a] if a < b]
    network = dict(bounds=BOUNDS, stops=STOPS, buylPlatforms=BUYL_PLATFORMS, entrances=entrances,
                   targets=list(links), vertices=vertices, edges=edges)
    return matrix, network


def write_script(filename, name, data):
    payload = json.dumps(data, separators=(',', ':'), ensure_ascii=False)
    (ASSETS / filename).write_text(f'{CREDIT}const {name} = {payload};\n', encoding='utf-8')


def main(files):
    if not files:
        raise SystemExit('Usage: python3 tools/campus.py west.osm east.osm')
    nodes, ways, doors = read_osm(files)
    layers, graph = build_map(nodes, ways)
    matrix, network = walking_data(nodes, graph, doors)
    write_script('campus.js', 'offlineCampus', layers)
    write_script('walking-network.js', 'walkingNetwork', network)
    (ASSETS / 'walks.json').write_text(json.dumps(matrix, indent=2) + '\n', encoding='utf-8')


if __name__ == '__main__':
    main(sys.argv[1:])
