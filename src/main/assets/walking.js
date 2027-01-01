// The campus network stores [latitude, longitude, ...metresToEachTarget] per vertex.
const walking = (() => {
    const MAX_ACCURACY_METRES = 80;
    const MAX_PATH_GAP_METRES = 80;
    const METRES_PER_MINUTE = 75;

    function withinBounds({lat, lng}, bounds) {
        return lat >= bounds.south && lat <= bounds.north && lng >= bounds.west && lng <= bounds.east;
    }

    function nearestEdge({lat, lng}, network) {
        let nearest = null;
        let bestGap = MAX_PATH_GAP_METRES;
        for (const [i, j] of network.edges) {
            const a = network.vertices[i], b = network.vertices[j];
            // Project onto the segment in local metres at the latitude of Brussels.
            const x = (lat - a[0]) * 111200, y = (lng - a[1]) * 70300;
            const dx = (b[0] - a[0]) * 111200, dy = (b[1] - a[1]) * 70300;
            const length = Math.hypot(dx, dy);
            if (!length) continue;
            const along = Math.max(0, Math.min(length, (x * dx + y * dy) / length));
            const gap = Math.hypot(x - along * dx / length, y - along * dy / length);
            if (gap < bestGap) {
                bestGap = gap;
                nearest = {a, b, gap, along, length};
            }
        }
        return nearest;
    }

    function distances(fix, network) {
        if (!withinBounds(fix, network.bounds) || !Number.isFinite(fix.accuracy)
                || fix.accuracy < 0 || fix.accuracy > MAX_ACCURACY_METRES) return {};
        const edge = nearestEdge(fix, network);
        if (!edge) return {};

        const {a, b, gap, along, length} = edge;
        const result = {};
        network.targets.forEach((name, index) => {
            const column = index + 2;
            result[name] = Math.round(gap + Math.min(along + a[column], length - along + b[column]));
        });
        return result;
    }

    function summary(metres, building) {
        const minutes = Math.max(1, Math.ceil(metres / METRES_PER_MINUTE) + (building ? 1 : 0));
        const rounded = Math.round(metres / 10) * 10 || '<10';
        return '~' + minutes + ' min walk · ' + rounded + ' m';
    }

    return {withinBounds, distances, summary, MAX_ACCURACY_METRES};
})();
