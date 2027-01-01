// Campus outlines adapted from fosdem.org/2027 (CC BY 4.0).
const buildings = {AW:[[[50.8122496,4.3804163],[50.8123924,4.3808894],[50.8123858,4.3808942],[50.8123879,4.380901],[50.8123107,4.3809591],[50.8123078,4.3809491],[50.8122102,4.3810226],[50.8122136,4.3810338],[50.8121357,4.3810935],[50.8121338,4.3810874],[50.8121254,4.3810937],[50.8120808,4.3809483],[50.8120625,4.3808894],[50.8119805,4.3806226],[50.8121191,4.3805168],[50.8122496,4.3804163]],[[50.8121906,4.3806188],[50.8122018,4.3806247],[50.8122369,4.3807402],[50.8122337,4.3807568],[50.812196,4.3807851],[50.8121608,4.3808115],[50.8121476,4.3808048],[50.8121143,4.3806934],[50.8121181,4.3806735],[50.8121536,4.3806467],[50.8121906,4.3806188]]],AY:[[[50.811495,4.3816547],[50.8115097,4.381702],[50.8116183,4.3820554],[50.811519,4.3821313],[50.8115159,4.3821213],[50.811485,4.3821449],[50.8114472,4.3821739],[50.8114502,4.3821836],[50.8113502,4.3822615],[50.8112835,4.3820443],[50.8112047,4.3817851],[50.8113414,4.3816785],[50.8114242,4.381614],[50.8114713,4.3815773],[50.811495,4.3816547]],[[50.8114251,4.3817876],[50.8114602,4.3819014],[50.8114568,4.3819182],[50.811384,4.3819738],[50.8113709,4.3819675],[50.8113366,4.3818547],[50.8113405,4.3818364],[50.8113785,4.3818074],[50.8114131,4.3817811],[50.8114251,4.3817876]]],AZ:[[[50.8112835,4.3820443],[50.8113502,4.3822615],[50.8113534,4.3822719],[50.8113561,4.3822806],[50.8113631,4.3822751],[50.8113968,4.3823848],[50.8113679,4.382407],[50.8113727,4.3824224],[50.8112677,4.3825032],[50.8111567,4.3821418],[50.8112835,4.3820443]]],B:[[[50.814331,4.3820096],[50.814337,4.3820111],[50.8143424,4.3820145],[50.8143464,4.3820201],[50.8143491,4.3820261],[50.8143507,4.3820322],[50.8143509,4.382041],[50.8143498,4.3820477],[50.8143472,4.3820545],[50.8143454,4.3820573],[50.8144181,4.3822593],[50.8144323,4.3822987],[50.8144452,4.3822865],[50.8144687,4.3823496],[50.8144657,4.3823522],[50.814491,4.3824208],[50.8144413,4.3824638],[50.8144334,4.3824414],[50.814357,4.382509],[50.8143655,4.3825333],[50.8143169,4.3825764],[50.8142926,4.3825087],[50.8142889,4.3825114],[50.8142648,4.3824484],[50.8142777,4.3824363],[50.8141918,4.3821938],[50.8141909,4.3821942],[50.8141896,4.3821948],[50.814182,4.3821946],[50.8141745,4.3821899],[50.81417,4.3821811],[50.8141695,4.3821705],[50.8141714,4.3821589],[50.8141752,4.3821484],[50.814183,4.3821396],[50.8141869,4.3821357],[50.8142,4.3821257],[50.8141822,4.3820729],[50.8142328,4.3820277],[50.8142833,4.3819824],[50.814302,4.3820326],[50.814331,4.3820096]]],F:[[[50.8134592,4.3818532],[50.8134667,4.3818779],[50.8134507,4.3818894],[50.8134816,4.3819842],[50.8134822,4.3819857],[50.8134973,4.3819744],[50.8135276,4.3820739],[50.8135124,4.3820854],[50.8135261,4.3821304],[50.8135746,4.3820934],[50.8136697,4.3824066],[50.8137383,4.3826323],[50.8137591,4.3826164],[50.813785,4.3827015],[50.8137634,4.3827179],[50.8137653,4.382724],[50.8137335,4.3827482],[50.8137175,4.3827604],[50.813769,4.38293],[50.8138022,4.3830392],[50.8137909,4.3830478],[50.8138073,4.3831016],[50.8137405,4.3831524],[50.8136901,4.3829927],[50.813653,4.3828643],[50.8136472,4.3828688],[50.813566,4.3829304],[50.813441,4.382518],[50.8133168,4.3821083],[50.8132774,4.3821382],[50.8132511,4.3820515],[50.8132742,4.382034],[50.8132553,4.3819716],[50.8132376,4.381913],[50.8132175,4.3819283],[50.8131192,4.3816048],[50.8130583,4.3814042],[50.8130488,4.3814114],[50.8130286,4.3813447],[50.813038,4.3813375],[50.8130091,4.381242],[50.8131159,4.3811609],[50.8131553,4.381131],[50.8132782,4.3810376],[50.8133043,4.3810178],[50.8133335,4.381114],[50.8133433,4.3811065],[50.8133637,4.3811738],[50.8133549,4.3811805],[50.8134858,4.3816123],[50.8134048,4.3816738],[50.8134185,4.3817179],[50.8134053,4.3817317],[50.813403,4.3817335],[50.8134325,4.3818309],[50.8134487,4.3818186],[50.8134592,4.3818532]]],H:[[[50.8127868,4.3793731],[50.8128265,4.379503],[50.8129207,4.3798118],[50.8130399,4.3802021],[50.8130903,4.3803671],[50.8131858,4.3806802],[50.8132218,4.380798],[50.8129416,4.3810112],[50.8128963,4.380863],[50.812879,4.3808762],[50.8128343,4.3807306],[50.8128518,4.3807173],[50.8127691,4.3804463],[50.8127652,4.380433],[50.8127387,4.3804532],[50.8127174,4.3803839],[50.8126939,4.3803073],[50.8127203,4.3802863],[50.8126794,4.3801524],[50.8125066,4.3795863],[50.8127868,4.3793731]]],J:[[[50.8133939,4.3788724],[50.8134346,4.3790052],[50.8134182,4.379016],[50.8134329,4.3790667],[50.8134125,4.3790827],[50.8134552,4.3792215],[50.8133199,4.3793259],[50.8132963,4.3792474],[50.8132711,4.3792663],[50.8132537,4.3792088],[50.8132304,4.3792262],[50.8132493,4.3792892],[50.8132467,4.3792912],[50.8132656,4.3793538],[50.8132954,4.37937],[50.8133193,4.379387],[50.8133565,4.379419],[50.8134231,4.3794909],[50.813442,4.3795158],[50.8134635,4.3795437],[50.8134605,4.3796464],[50.8134545,4.3797189],[50.8134471,4.3797933],[50.813442,4.3798203],[50.8134355,4.3798554],[50.813429,4.3798797],[50.8134239,4.3798989],[50.8134124,4.3799274],[50.8134007,4.3799516],[50.8133909,4.3799657],[50.8133765,4.3799837],[50.8133635,4.3799933],[50.8133462,4.3800031],[50.8133358,4.3800067],[50.8133245,4.3800087],[50.813302,4.3800081],[50.8132841,4.3800028],[50.8132763,4.38],[50.8132723,4.3799987],[50.8132465,4.3799849],[50.813229,4.3799747],[50.813204,4.3799554],[50.8131557,4.3799146],[50.8130863,4.3798281],[50.8130863,4.3797547],[50.8130863,4.3797164],[50.8130954,4.3795648],[50.8131025,4.3795257],[50.8131142,4.3794569],[50.8130281,4.3795274],[50.8130343,4.3795477],[50.8129188,4.3796347],[50.8128688,4.3794689],[50.8128639,4.3794525],[50.8128629,4.3794492],[50.8128392,4.379467],[50.8127975,4.3793251],[50.8130388,4.3791423],[50.8130513,4.3791823],[50.8131088,4.3791396],[50.8131662,4.3790969],[50.8131521,4.3790558],[50.8133939,4.3788724]]],K:[[[50.8149054,4.3814243],[50.8149699,4.3816358],[50.8150307,4.3818351],[50.8150225,4.3818413],[50.8150118,4.3818494],[50.8149999,4.3818585],[50.8145618,4.3821914],[50.8145532,4.3821631],[50.81452,4.3821872],[50.8145048,4.3821288],[50.8144944,4.382042],[50.8144929,4.3819659],[50.8144363,4.3817803],[50.8148828,4.3814414],[50.8148875,4.3814378],[50.8148978,4.3814301],[50.8149054,4.3814243]]],U:[[[50.8131024,4.3826643],[50.8129473,4.382149],[50.8128652,4.3818863],[50.8127801,4.3816118],[50.8127891,4.3815797],[50.812767,4.3815689],[50.8127626,4.3815544],[50.8123391,4.3818803],[50.8117382,4.3823427],[50.8113167,4.3826671],[50.8116636,4.3837666],[50.8118706,4.3836077],[50.8118536,4.3835563],[50.8118689,4.3835443],[50.8118868,4.3835984],[50.8120056,4.3835084],[50.8118433,4.3829758],[50.8117242,4.3825851],[50.8117819,4.3825412],[50.8121399,4.382269],[50.8122985,4.3821501],[50.8124165,4.3820616],[50.8124716,4.3820178],[50.8125971,4.3824248],[50.8127539,4.3829331],[50.8131024,4.3826643]]]};

const campusCentre = [50.8131, 4.3824];
const campus = L.map('map', {zoomSnap:0.1}).setView(campusCentre, 16);
const tiles = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
}).addTo(campus);

const dark = document.documentElement.classList.contains('dark');
// A local canvas below the online tiles fills missing tiles even on partial connections.
const offlinePane = campus.createPane('offline');
offlinePane.style.zIndex = 150;
offlinePane.style.pointerEvents = 'none';
const base = L.canvas({pane:'offline',padding:0.25}).addTo(campus);
for (const [layer,light,night,width] of [
    ['green','#c9e6c6','#20382f',0], ['water','#a7d7e8','#20394d',0],
    ['building','#d6cfc9','#363145',0], ['road','#fff','#544e63',5],
    ['walk','#b6a58f','#847691',1.8]
]) {
    const style = {renderer:base,interactive:false,stroke:width>0,weight:width,
        color:dark?night:light,fillOpacity:1,smoothFactor:1};
    const paths = offlineCampus[layer];
    if (!paths?.length) continue;
    if (width) L.polyline(paths,style).addTo(campus);
    else L.polygon(paths.map(path=>[path]),style).addTo(campus);
}
campus.attributionControl.addAttribution('<a href="https://www.openstreetmap.org/copyright">Campus © OSM · ODbL</a>');
const offlineControl = L.control({position:'bottomleft'});
offlineControl.onAdd = () => {
    const toggle = L.DomUtil.create('button','offline-toggle');
    toggle.textContent = 'Offline map';
    L.DomEvent.disableClickPropagation(toggle);
    toggle.onclick = () => {
        const offline = campus.hasLayer(tiles);
        if (offline) {
            campus.removeLayer(tiles);
            campus.setView(campusCentre,16);
        } else tiles.addTo(campus);
        toggle.textContent = offline ? '✓ Offline · Go online' : 'Offline map';
        toggle.classList.toggle('enabled',offline);
        toggle.setAttribute('aria-pressed',String(offline));
    };
    return toggle;
};
offlineControl.addTo(campus);

const selected = location.hash.slice(1);
for (const [name, outline] of Object.entries(buildings)) {
    const focused = name === selected;
    const polygon = L.polygon(outline, {
        color: dark ? (focused ? '#55efce' : '#ec9afe') : (focused ? '#5128a0' : '#a3238e'),
        weight: focused ? 3 : 2,
        fillOpacity: focused ? 0.35 : 0.12
    }).addTo(campus);
    const offset = name === 'AY' ? [-10, -6] : name === 'AZ' ? [10, 6] : [0, 0];
    polygon.bindTooltip(name, {
        permanent: true, direction: 'center', className: 'map-label', offset
    });
    function showTracks() {
        location.href = 'planner://building/' + name;
    }
    polygon.on('click', showTracks);
    const label = polygon.getTooltip().getElement();
    label.style.pointerEvents = 'auto';
    L.DomEvent.on(label, 'click', event => {
        L.DomEvent.stop(event);
        showTracks();
    });
    if (focused) campus.fitBounds(polygon.getBounds(), {padding: [40, 40], maxZoom: 18});
}

const {stops, buylPlatforms} = walkingNetwork;
const allStops = [...stops, ...buylPlatforms];
const isPlatform = id => buylPlatforms.some(([point]) => point === id);
const stopMarkers = new Map();
const stopBounds = L.latLngBounds([]);
const platformLayer = L.layerGroup();
const buylGroup = L.layerGroup();
const vehicle = '<svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor"><path fill-rule="evenodd" d="M5 19q-2-1-2-4V5q0-4 9-4t9 4v10q0 3-2 4v3h-3v-2H8v2H5zM6 6v6h12V6zM6 15v2h3v-2zm9 0v2h3v-2z"/></svg>';
for (const [id, name, lat, lng] of allStops) {
    const platform = isPlatform(id);
    stopBounds.extend([lat, lng]);
    const icon = L.divIcon({className:'stop', html:vehicle, iconSize:[42,42]});
    const layer = platform ? platformLayer : id==='BUYL' ? buylGroup : campus;
    const marker = L.marker([lat,lng], {icon, title:name + ' · Departures'}).addTo(layer);
    stopMarkers.set(id,marker);
    marker.on('click', () => selectStop(id));
    const side = id==='BUYL' ? 'left' : id==='ULB' ? 'right'
        : ['JEANNE','LEGRAND','IXELLES','2351','3480'].includes(id) ? 'top' : 'bottom';
    const offset = {top:[0,-14],right:[14,0],bottom:[0,14],left:[-14,0]}[side];
    const label = document.createElement('div');
    label.textContent = name;
    label.style.pointerEvents = 'auto';
    L.DomEvent.on(label, 'click', e => {
        L.DomEvent.stop(e);
        marker.fire('click');
    });
    marker.bindTooltip(label, {permanent:true, direction:side, offset, className:'stop-name'});
}
function highlightStop() {
    for (const [id,marker] of stopMarkers) {
        const chosen = id===selectedStop || (id==='BUYL' && isPlatform(selectedStop))
            || (selectedStop==='BUYL' && isPlatform(id));
        marker.getElement()?.classList.toggle('chosen',chosen);
    }
}
const button = L.DomUtil.create('button','stop-control');
function adjustLabels() {
    const split = campus.getZoom() >= 17;
    campus.removeLayer(split ? buylGroup : platformLayer);
    campus.addLayer(split ? platformLayer : buylGroup);
    highlightStop();
    button.innerHTML = vehicle + (campus.getZoom() < 16 ? ' Campus' : ' All stops');
    campus.getContainer().classList.toggle('overview', campus.getZoom() < 16);
    campus.getContainer().classList.toggle('city', campus.getZoom() < 14);
}
campus.on('zoomend', adjustLabels);
const overview = L.control({position:'topright'});
overview.onAdd = function () {
    L.DomEvent.disableClickPropagation(button);
    button.onclick = () => {
        closeDetail();
        if (campus.getZoom() < 16) campus.setView(campusCentre,16);
        else campus.fitBounds(stopBounds, {padding:[50,62], maxZoom:15.9});
    };
    return button;
};
overview.addTo(campus);

// Vehicle locations are estimates along GTFS shapes, not GPS fixes.
// Lay out the badges around their points so vehicles at one stop remain selectable.
// Leaflet's default marker pane sits below permanent stop tooltips.
campus.createPane('vehicles').style.zIndex = 660;
const fleet = L.layerGroup().addTo(campus);
let estimates = [];
let live = false;
let selectedVehicle = null;
let selectedStop = '';
adjustLabels();
let filterLine = '', filterDirection = '';
let departures = [], fetched = 0;
const routeLayer = L.layerGroup().addTo(campus);
const sheet = document.getElementById('sheet');
const filters = document.getElementById('filters');
const lineFilter = document.getElementById('line');
const directionFilter = document.getElementById('direction');
let attribution = '';
let following = false;
let moving = [];
let animation, clock;
const feedTime = document.getElementById('feed-time');

function updateClock(data) {
    clearInterval(clock);
    feedTime.hidden = !data;
    if (!data) return;
    const time = new Intl.DateTimeFormat('en-GB',{timeZone:'Europe/Brussels',hour:'2-digit',
        minute:'2-digit',second:'2-digit'}).format(data.updatedAt);
    function tick() {
        const remaining = Math.ceil(data.interval - (Date.now()-data.updatedAt)/1000);
        feedTime.textContent = 'Updated '+time+' · '+(remaining>0 ? remaining+' s' : 'Updating…');
    }
    tick();
    clock = setInterval(tick,1000);
}

let followingFrame = false;
function centerVehicle() {
    if (!selectedVehicle) return;
    const point = campus.project(selectedVehicle);
    point.y += sheet.offsetHeight/2;
    campus.panTo(campus.unproject(point),{animate:false});
}

let startedAt;
function animateFleet(time) {
    if (!live || !estimates.length) return;
    if (startedAt == null) startedAt = time;
    for (const item of estimates) vehicleMotion.advance(item,time-startedAt);
    for (const {item,symbol,arrow,badge,connector,offset} of moving) {
        const loc = [item.lat,item.lng];
        symbol.setLatLng(loc);
        if (arrow) arrow.style.transform = 'rotate('+item.angle+'deg)';
        if (badge) {
            const pos = campus.layerPointToLatLng(campus.latLngToLayerPoint(loc).add(offset));
            badge.setLatLng(pos);
            connector.setLatLngs([loc,pos]);
        }
    }
    if (following && moving.some(m => m.item === selectedVehicle)) {
        followingFrame = true;
        try { centerVehicle(); } finally { followingFrame = false; }
    }
    if (estimates.some(item => item.motion)) animation = requestAnimationFrame(animateFleet);
    else drawFleet();
}

function lineColor(item) {
    return item.color || window.lineColors?.[item.line] || (dark ? '#9aebff' : '#0059bd');
}

function drawFleet() {
    fleet.clearLayers();
    moving = [];
    if (!estimates.length) return;
    const rect = campus.getContainer().getBoundingClientRect();
    const occupied = Array.from(document.querySelectorAll('.stop svg, .stop-name, .entrance span, #walk-status, .map-label, .leaflet-control, #sheet, #filters, #feed-time'))
        .filter(el => getComputedStyle(el).visibility !== "hidden")
        .map(el => el.getBoundingClientRect()).filter(r => r.width)
        .map(r => [r.left-rect.left, r.top-rect.top, r.right-rect.left, r.bottom-rect.top]);
    const visible = selectedVehicle && campus.getZoom()<14 ? [selectedVehicle] : estimates.filter(matches);
    if (selectedVehicle) visible.sort((a,b) => Number(b===selectedVehicle)-Number(a===selectedVehicle));
    for (const {lat, lng} of visible) {
        const {x,y} = campus.latLngToContainerPoint([lat,lng]);
        occupied.push([x-19,y-19,x+19,y+19]);
    }
    for (const item of visible) {
        const {lat, lng, angle, line, destination, bus} = item;
        const w = 16 + Math.max(0,line.length-2)*4;
        const p = campus.latLngToContainerPoint([lat,lng]);
        if (p.x<0 || p.y<0 || p.x>rect.width || p.y>rect.height) continue;
        let pos;
        // Keep the label on the same side of the icon across refreshes.
        for (const radius of [0,35,46,60,78,100,120]) {
            if (!radius && !item.offset) continue;
            for (let i=0; i<(radius ? 12 : 1); i++) {
                const angle = i*Math.PI/6;
                const x = p.x + (radius ? radius*Math.sin(angle) : item.offset.x);
                const y = p.y + (radius ? -radius*Math.cos(angle) : item.offset.y);
                if (x<w+2 || y<14 || x>rect.width-w-2 || y>rect.height-14) continue;
                if (occupied.some(([l,t,r,b]) => x>l-w-2 && x<r+w+2 && y>t-14 && y<b+14)) continue;
                occupied.push([x-w,y-12,x+w,y+12]);
                pos = campus.containerPointToLatLng([x,y]);
                break;
            }
            if (pos) break;
        }
        // The STIB symbol stays centred on the report. Only the line number
        // moves to avoid other markers, including vehicles sharing a position.
        const active = item===selectedVehicle ? ' active' : '';
        const title = (bus ? 'Bus ' : 'Tram ') + line + ' → ' + destination + ' · Estimated position';
        const motion = {item};
        if (item.motion) moving.push(motion);
        const symbol = document.createElement('span');
        const image = document.createElement('img');
        image.src = bus ? 'bus.svg' : 'tramway.svg';
        image.alt = bus ? 'Bus' : 'Tram';
        symbol.append(image);
        if (angle != null) {
            const arrow = document.createElement('span');
            arrow.className = 'bearing';
            arrow.style.transform = 'rotate(' + angle + 'deg)';
            symbol.append(arrow);
            motion.arrow = arrow;
        }
        const vehicleIcon = L.divIcon({className:'vehicle-symbol'+active,html:symbol,iconSize:[32,32]});
        motion.symbol = L.marker([lat,lng],{icon:vehicleIcon,pane:'vehicles',title,zIndexOffset:active ? 1600 : 800,
            autoPanOnFocus:false}).addTo(fleet);
        motion.symbol.on('click', () => selectVehicle(item));
        if (!pos) continue;
        motion.connector = L.polyline([[lat,lng],pos], {color:dark ? '#ffbe38' : '#392456',
            weight:1.6, interactive:false}).addTo(fleet);
        const badge = document.createElement('span');
        badge.textContent = line;
        const icon = L.divIcon({className:'live-marker'+active, html:badge, iconSize:[w*2,24]});
        const marker = L.marker(pos,{icon,pane:'vehicles',title,zIndexOffset:1000,autoPanOnFocus:false}).addTo(fleet);
        marker.getElement().style.borderColor = lineColor(item);
        marker.getElement().classList.toggle('late',item.delay>=30);
        motion.badge = marker;
        motion.offset = item.offset = campus.latLngToLayerPoint(pos).subtract(campus.latLngToLayerPoint([lat,lng]));
        marker.on('click', () => selectVehicle(item));
    }
}
campus.on('moveend', () => { if (!followingFrame) drawFleet(); });

function approaching(item,id) {
    return item.stops.slice(item.index+(item.atStop ? 0 : 1)).some(stop => stop.id===id || stop.point===id);
}
function matches(item) {
    return (!selectedStop || approaching(item,selectedStop)) &&
        (!filterLine || item.line===filterLine) &&
        (!filterDirection || item.destination===filterDirection);
}

function options(select,values,current,label) {
    const counts = new Map();
    for (const value of values) counts.set(value,(counts.get(value)||0)+1);
    if (current && !counts.has(current)) counts.set(current,0);
    select.replaceChildren(new Option(label+' · '+values.length,''));
    for (const [key,n] of [...counts].sort(([a],[b]) => a.localeCompare(b,'en',{numeric:true}))) {
        select.add(new Option(key+' · '+n,key));
    }
    select.value = current;
}
function updateFilters() {
    filters.hidden = !live || !!selectedVehicle;
    const items = estimates.filter(v => !selectedStop || approaching(v,selectedStop));
    options(lineFilter,items.map(v=>v.line),filterLine,'All lines');
    options(directionFilter,items.filter(v=>!filterLine || v.line===filterLine)
        .map(v=>v.destination),filterDirection,'Direction');
}
lineFilter.onchange = () => {
    filterLine = lineFilter.value;
    filterDirection = '';
    fitFiltered();
};
directionFilter.onchange = () => { filterDirection = directionFilter.value; fitFiltered(); };
function fitFiltered() {
    render();
    const points = estimates.filter(matches).map(v=>[v.lat,v.lng]);
    if (selectedStop) points.push(stopMarkers.get(selectedStop).getLatLng());
    if (points.length) campus.fitBounds(L.latLngBounds(points),{
        paddingTopLeft:[55,95],paddingBottomRight:[55,sheet.offsetHeight+80],maxZoom:16.5});
}

function row(tag,text,style='') {
    const el = document.createElement(tag);
    el.className = style;
    el.textContent = text;
    sheet.append(el);
    return el;
}
function closeDetail() {
    following = false;
    selectedStop = '';
    selectedVehicle = null;
    render();
}
campus.on('click', closeDetail);
function selectVehicle(item) {
    following = false;
    selectedVehicle = item;
    selectedStop = '';
    render();
    campus.panInside([item.lat,item.lng], {paddingTopLeft:[55,85],paddingBottomRight:[55,sheet.offsetHeight+92]});
}
function selectStop(id) {
    following = false;
    selectedVehicle = null;
    selectedStop = id;
    filterLine = filterDirection = '';
    render();
    const center = stopMarkers.get(id).getLatLng();
    const incoming = estimates.filter(matches);
    if (incoming.length && !isPlatform(id)) {
        campus.fitBounds(L.latLngBounds([center,...incoming.map(v=>[v.lat,v.lng])]),{
            paddingTopLeft:[62,100],paddingBottomRight:[62,sheet.offsetHeight+90],maxZoom:17});
    } else {
        campus.panInside(center,{paddingTopLeft:[75,110],paddingBottomRight:[75,sheet.offsetHeight+(isPlatform(id) ? 128 : 96)]});
    }
}
function vehicleDetail(item) {
    const {index,stops,path,atStop,line,destination,bus,left,seconds} = item;
    const next = stops[index+1];
    const color = lineColor(item);
    L.polyline(path,{color:dark?'#16122a':'white',weight:9,interactive:false}).addTo(routeLayer);
    L.polyline(path,{color,weight:5,interactive:false}).addTo(routeLayer);
    for (const stop of stops) {
        L.circleMarker(path[stop.vertex],{radius:stop===next?7:4,weight:2,color,
            fillColor:stop===next?'#ffbf24':'white',fillOpacity:1,interactive:false}).addTo(routeLayer);
    }
    const title = row('h3',(bus?'Bus ':'Tram ')+line+' → '+destination);
    title.style.borderLeft = '6px solid '+color;
    title.style.paddingLeft = '8px';
    row('div',(atStop?'At ':'Previous · ')+stops[index].name,'muted');
    if (next) {
        const time = seconds>0 ? ' · '+wait(seconds*1000) : '';
        row('strong','Next · '+next.name+' · ≈ '+left+' m'+time);
        const later = stops.slice(index+2,index+5);
        if (later.length) row('div','Then · '+later.map(s=>s.name).join(' → '));
    }
    if (Number.isFinite(item.delay)) {
        const seconds = Math.abs(item.delay);
        const timing = seconds < 30 ? 'On time' : Math.round(seconds/60)+' min '+(item.delay>0?'late':'early');
        row('div','Last stop · '+timing,seconds<30?'ontime':item.delay>0?'late':'early');
    }
    row('small',item.inferred?'Estimated route and timing · direction inferred':'Estimated position and timing · GTFS');
    for (const end of [stops[0],stops[stops.length-1]]) {
        const label = document.createElement('span');
        label.textContent = end.name;
        L.circleMarker(path[end.vertex],{radius:6,color,weight:3,fillColor:'white',fillOpacity:1,interactive:false})
            .bindTooltip(label,{permanent:true,direction:'top',className:'terminus'}).addTo(routeLayer);
    }
    const follow = row('button',following?'Following ✓':'Follow','action');
    follow.classList.toggle('tracking',following);
    follow.onclick = () => {
        following = !following;
        render();
        if (following) {
            campus.setZoom(Math.max(16,campus.getZoom()),{animate:false});
            centerVehicle();
        }
    };
    row('button','Full route','action').onclick = () => {
        following = false;
        follow.classList.remove('tracking');
        follow.textContent = 'Follow';
        campus.fitBounds(L.latLngBounds(path),{paddingTopLeft:[52,96],paddingBottomRight:[52,sheet.offsetHeight+68]});
    };
    if (next && next.id) row('button',next.name+' ›','action').onclick = () => {
        if (isPlatform(next.point)) {
            campus.setView(stopMarkers.get(next.point).getLatLng(),Math.max(17,campus.getZoom()),{animate:false});
            selectStop(next.point);
        } else selectStop(next.id);
    };
}
function wait(ms) {
    return ms<60000 ? '<1 min' : Math.ceil(ms/60000)+' min';
}
function upcoming(id) {
    const now = Date.now();
    if (now<fetched || now-fetched>=120000) return [];
    return departures.filter(d=>(d[0]===id || d[5]===id) && d[3]>=now);
}
function stopDetail(id) {
    const platform = isPlatform(id);
    const name = (platform ? buylPlatforms : stops).find(s=>s[0]===id)[1];
    row('h3',name);
    updateStopWalk(row('div', '', 'walk'));
    if (platform) row('div','STIB stop '+id,'muted');
    if (live) {
        const incoming = estimates.filter(matches);
        const lines = [...new Set(incoming.map(v=>v.line))];
        row('div',incoming.length ? incoming.length+' approaching or here · '+lines.join(', ') :
            'No matching vehicles nearby','muted');
    }
    for (const [,line,head,time,note] of upcoming(id).slice(0,3)) {
        const entry = row('div',line+' → '+head+(note?' · '+note:''),'departure');
        const minutes = document.createElement('strong');
        minutes.textContent = wait(time-Date.now());
        entry.append(minutes);
    }
    if (platform) row('button','All platforms','action').onclick = () => selectStop('BUYL');
    row('button',platform ? 'All Buyl departures ›' : 'Departures ›','action').onclick = () => {
        location.href='planner://stop/'+(platform ? 'BUYL' : id);
    };
}
function render() {
    campus.getContainer().classList.toggle("route-selected",!!selectedVehicle);
    routeLayer.clearLayers();
    updateFilters();
    sheet.replaceChildren();
    sheet.hidden = !selectedVehicle && !selectedStop;
    document.body.classList.toggle('detail',!sheet.hidden);
    highlightStop();
    if (!sheet.hidden) {
        const close = row('button','×','close');
        close.setAttribute('aria-label','Close');
        close.onclick = closeDetail;
        if (selectedVehicle) vehicleDetail(selectedVehicle);
        else stopDetail(selectedStop);
    }
    drawFleet();
}

let source;
window.showVehicles = function (data) {
    if (attribution) campus.attributionControl.removeAttribution(attribution);
    attribution = data ? data.source + ' · STIB-MIVB – Open Data – ' + data.date : '';
    if (attribution) campus.attributionControl.addAttribution(attribution);
    cancelAnimationFrame(animation);
    updateClock(data);
    live = !!data;
    const previous = estimates;
    estimates = data ? data.points.map(v=>({...v,...data.routes[v.shape]})) : [];
    const matches = data && source === data.source
        ? vehicleMotion.match(previous,estimates,data.interval) : new Map();
    source = data?.source;
    if (selectedVehicle) selectedVehicle = estimates.find(v => matches.get(v) === selectedVehicle);
    for (const [item,old] of matches) vehicleMotion.prepare(old,item);
    startedAt = null;
    if (estimates.some(item => item.motion)) animation = requestAnimationFrame(animateFleet);
    if (!live) filterLine = filterDirection = '';
    if (!selectedVehicle) following = false;
    render();
    if (following) centerVehicle();
};
function updateDepartures() {
    for (const [id,name] of allStops) {
        const next = upcoming(id)[0];
        const marker = stopMarkers.get(id);
        const label = marker.getTooltip().getContent();
        label.textContent = name;
        if (next) {
            const badge = document.createElement('div');
            badge.textContent = next[1]+' · '+wait(next[3]-Date.now());
            label.append(badge);
        }
        if (campus.hasLayer(marker)) marker.getTooltip().update();
    }
    if (selectedStop) render();
    else drawFleet();
}
let departureTimer;
window.showDepartures = function (rows,time) {
    departures = rows;
    fetched = time;
    clearInterval(departureTimer);
    updateDepartures();
    departureTimer = setInterval(()=>{
        updateDepartures();
        if (Date.now()-fetched>=120000) clearInterval(departureTimer);
    },10000);
};
window.focusStop = function(id) {
    const stop = stops.find(entry => entry[0] === id);
    if (stop) {
        campus.setView([stop[2],stop[3]],17);
        selectStop(id);
    }
};

const positionLayer = createPositionLayer(campus, campusCentre, closeDetail);
const entrances = createEntranceLayer(campus, walkingNetwork.entrances);
let summaries = {};

function updateStopWalk(label) {
    const summary = summaries[selectedStop];
    label.textContent = summary ? 'From here · ' + summary : '';
    label.hidden = !summary;
}

// Android reads the returned summaries for the building picker and room dialog.
window.showPosition = (fix, status, centre) => {
    summaries = positionLayer.update(fix, status, centre && !selected && !selectedStop, selected);
    const label = sheet.querySelector('.walk');
    if (label) updateStopWalk(label);
    return summaries;
};

window.showEntrances = name => {
    closeDetail();
    entrances.focus(name);
    drawFleet();
};
