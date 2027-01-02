// Leaflet layers used by the campus map. Android owns the location permission.
function createPositionLayer(map, campusCentre, closeDetail) {
    const button = L.DomUtil.create('button', 'locate');
    button.setAttribute('aria-label', 'My location');
    button.innerHTML = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="3" fill="currentColor"/><path d="M12 0v4m0 16v4M0 12h4m16 0h4"/></svg>';
    L.DomEvent.disableClickPropagation(button);
    const control = L.control({position:'topleft'});
    control.onAdd = () => button;
    control.addTo(map);

    const status = document.getElementById('walk-status');
    const circle = L.circle([0,0], {interactive:false, color:'#2065e9', weight:1, fillOpacity:0.1});
    map.createPane('position').style.zIndex = 655;
    const marker = L.circleMarker([0,0], {pane:'position', interactive:false, color:'white',
        weight:3, radius:8, fillColor:'#2065e9', fillOpacity:1});
    let outside = false;

    button.onclick = () => {
        if (outside) {
            closeDetail();
            map.setView(campusCentre, 16);
        } else if (map.hasLayer(marker)) {
            closeDetail();
            map.setView(marker.getLatLng(), Math.max(17, map.getZoom()));
        } else {
            location.href = 'planner://location';
        }
    };

    function showStatus(text) {
        status.textContent = text;
        status.hidden = !text;
    }

    function update(fix, message, centre, selectedBuilding) {
        outside = !!fix && !walking.withinBounds(fix, walkingNetwork.bounds);
        button.classList.toggle('enabled', !!fix && !outside);
        if (!fix || outside) {
            circle.remove();
            marker.remove();
            showStatus(outside ? 'Outside the campus area' : message);
            return {};
        }

        circle.setLatLng(fix).setRadius(fix.accuracy).addTo(map);
        marker.setLatLng(fix).addTo(map).bringToFront();
        if (fix.accuracy > walking.MAX_ACCURACY_METRES) {
            showStatus('Low accuracy · ±' + fix.accuracy + ' m');
            return {};
        }

        const distances = walking.distances(fix, walkingNetwork);
        if (!Object.keys(distances).length) {
            showStatus('Outside walking network');
            return {};
        }
        const summaries = {};
        for (const [id, metres] of Object.entries(distances)) {
            summaries[id] = walking.summary(metres, Object.prototype.hasOwnProperty.call(buildings, id));
        }
        showStatus(summaries[selectedBuilding] ? 'From here · ' + summaries[selectedBuilding]
            : 'My location · ±' + fix.accuracy + ' m');
        if (centre) map.setView(fix, 17);
        return summaries;
    }

    return {update};
}

function entrancePopup(door, title) {
    const info = document.createElement('div');
    info.className = 'entrance-info';
    const heading = document.createElement('strong');
    heading.textContent = title;
    info.append(heading);
    const access = {yes:'Wheelchair accessible', limited:'Limited wheelchair access', no:'No wheelchair access'};
    const details = [door.side, door.level != null ? 'Level ' + door.level : '', access[door.wheelchair]];
    for (const text of details.filter(Boolean)) {
        const line = document.createElement('div');
        line.textContent = text;
        info.append(line);
    }
    const source = document.createElement('small');
    source.textContent = (door.source || 'OpenStreetMap') + ' · Opening during FOSDEM unconfirmed';
    info.append(source);
    return info;
}

function entranceMarker(door) {
    const title = door.ref + (door.main ? ' · Main entrance' : ' · Entrance');
    const symbol = document.createElement('span');
    symbol.innerHTML = '<svg width="14" height="16" viewBox="0 0 16 18" fill="none" stroke="currentColor" stroke-width="2"><path d="M5 6V2h9v14H5v-4M0 9h10M7 6l3 3-3 3"/></svg>';
    const showRef = door.building === 'U' || door.building === 'H';
    if (showRef) symbol.append(door.ref);
    // Keep the dot on the door. Put labels on opposite sides of close pairs.
    const below = ['H · J', 'H1', 'UB1', 'UC1'].includes(door.ref)
        || (door.building === 'F' && door.level === '0');
    const width = showRef ? 54 : 32;
    const icon = L.divIcon({
        className:'entrance' + (door.main ? ' main' : '') + (below ? ' below' : ''),
        html:symbol, iconSize:[width,42], iconAnchor:[width/2,below ? 5 : 37],
        popupAnchor:[0,below ? -5 : -37]
    });
    return L.marker(door.position, {icon, title, zIndexOffset:300})
        .bindPopup(entrancePopup(door, title), {
            maxWidth:210, autoPanPaddingTopLeft:[40,105], autoPanPaddingBottomRight:[30,65]
        });
}

function createEntranceLayer(map, doors) {
    const minZoom = 18;
    const groups = new Map();
    for (const door of doors) {
        if (!groups.has(door.building)) groups.set(door.building, L.featureGroup());
        const group = groups.get(door.building);
        if (door.steps) {
            const path = [door.steps, door.position];
            group.addLayer(L.polyline(path, {interactive:false, color:'white', weight:7, opacity:1}));
            group.addLayer(L.polyline(path, {interactive:false, color:'#075b54', weight:5,
                lineCap:'butt', dashArray:'2 2', opacity:1}));
        }
        group.addLayer(entranceMarker(door));
    }

    // Isolate adjacent doors on shared walls until the user pans or zooms out.
    let focused = null;
    let focusZoom = minZoom;
    function update() {
        if (map.getZoom() < focusZoom) focused = null;
        for (const group of groups.values()) {
            if (focused ? focused === group : map.getZoom() >= minZoom) group.addTo(map);
            else group.remove();
        }
    }

    function focus(name) {
        const group = groups.get(name);
        if (!group) return;
        map.closePopup();
        const bounds = group.getBounds().extend(L.latLngBounds(buildings[name]));
        // F and U can be wider than the screen at the normal door zoom.
        const size = map.getSize();
        const padding = L.point(Math.min(88, size.x/4), Math.min(160, size.y/3));
        const zoom = Math.min(19, map.getBoundsZoom(bounds, false, padding));
        focusZoom = Math.min(minZoom, zoom);
        focused = group;
        map.setView(bounds.getCenter(), zoom, {animate:false});
        update();
    }

    map.on('dragstart', () => {
        if (!focused) return;
        focused = null;
        update();
    });
    map.on('zoomend', update);
    update();
    return {focus};
}
