const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');

function asset(file, name) {
    const source = fs.readFileSync(__dirname + '/../../main/assets/' + file, 'utf8');
    return vm.runInNewContext(source + '\n' + name);
}

const network = asset('walking-network.js', 'walkingNetwork');
const walking = asset('walking.js', 'walking');
const campus = {lat:50.8131, lng:4.3824, accuracy:5};

test('remote and imprecise fixes skip the pedestrian network', () => {
    const boundsOnly = {bounds:network.bounds};
    const sydney = {lat:-33.8688, lng:151.2093, accuracy:5};
    assert.equal(walking.withinBounds(sydney, network.bounds), false);
    for (const fix of [sydney, {...campus, accuracy:81}, {...campus, accuracy:NaN}]) {
        assert.equal(Object.keys(walking.distances(fix, boundsOnly)).length, 0);
    }
});

test('a projected fix uses the nearest path and the cheaper endpoint per destination', () => {
    const point = (north, east, a, b) => [campus.lat+north/111200, campus.lng+east/70300, a, b];
    const sample = {
        bounds:network.bounds, targets:['A','B'], edges:[[0,1],[2,3],[3,3]],
        vertices:[point(-30,20,0,0),point(70,20,0,0),point(-30,5,7,90),point(70,5,85,1)]
    };
    const distances = walking.distances(campus,sample);
    assert.equal(distances.A, 5+30+7);
    assert.equal(distances.B, 5+70+1);
    const far = {...campus, lng:campus.lng-100/70300};
    assert.equal(Object.keys(walking.distances(far, sample)).length, 0);
});

test('campus distances cover every mapped entrance group, stop and Buyl platform', () => {
    const distances = walking.distances(campus, network);
    const buildings = new Set(network.entrances.map(door => door.building));
    const stops = [...network.stops, ...network.buylPlatforms];
    assert.equal(buildings.size, 9);
    assert.equal(stops.length, 11);
    for (const id of [...buildings, ...stops.map(stop => stop[0])]) {
        assert.ok(Number.isFinite(distances[id]), id);
    }
    // Avenue Paul Héger explicitly permits walking despite the general access tag.
    assert.ok(distances.J < 320);
    const platform = {lat:50.817442, lng:4.380672, accuracy:5};
    assert.ok(walking.distances(platform,network)['2397'] < 10);
});

test('building estimates include one extra minute for entry', () => {
    assert.equal(walking.summary(150, true), '~3 min walk · 150 m');
    assert.equal(walking.summary(150, false), '~2 min walk · 150 m');
    assert.equal(walking.summary(0, false), '~1 min walk · <10 m');
});

test('building H uses both ULB doors on Avenue Paul Héger for walking estimates', () => {
    const doors = network.entrances.filter(door => door.building === 'H');
    assert.equal(doors.length, 3);
    const lower = doors.filter(d => d.level === '1');
    assert.deepEqual(Array.from(lower, d => d.ref).sort(), ['H1', 'H2']);
    assert.ok(doors.some(d => d.side.includes('Janson') && d.level == null));
    for (const [lat, lng] of [[50.812592, 4.379865], [50.812850, 4.380804]]) {
        assert.ok(walking.distances({lat, lng, accuracy:5}, network).H <= 12);
    }
    const matrix = JSON.parse(fs.readFileSync(__dirname + '/../../main/assets/walks.json', 'utf8'));
    assert.ok(matrix.AW.H < 100 && matrix.F.H < 110);
    assert.ok(matrix.J.H < 10); // The upper entrance still connects to Janson.
    for (const [id, metres] of Object.entries(matrix.H)) assert.equal(matrix[id].H, metres);
});
