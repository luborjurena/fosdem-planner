// Display the latest report between polls. Only interpolate *to* a received
// position, never past it. All distances in this file are in metres.
const vehicleMotion = (() => {
    function distance(a,b) {
        return Math.hypot((a[0]-b[0])*111200, (a[1]-b[1])*70300);
    }

    // Without a trip ID, require a unique match in both directions. Two buses
    // queued at a stop are not enough information to follow either of them.
    function match(before,after,interval) {
        const matches = new Map();
        const claimed = new Set();
        for (const old of before) {
            const candidates = after.filter(item => {
                if (old.uuid || item.uuid) return old.uuid && item.uuid === old.uuid;
                return old.shape === item.shape && old.line === item.line &&
                    item.index >= old.index && item.index <= old.index+1 &&
                    (old.index !== item.index || item.left <= old.left+15) &&
                    distance([old.lat,old.lng],[item.lat,item.lng]) < Math.min(650,interval*18);
            });
            if (candidates.length !== 1) continue;
            const item = candidates[0];
            if (claimed.has(item)) matches.delete(item);
            else matches.set(item,old);
            claimed.add(item);
        }
        return matches;
    }

    // Find the edge containing the reported position, limited to its stop pair.
    function edge(item) {
        const start = item.stops[item.index].vertex;
        const end = item.stops[item.index+1]?.vertex ?? start;
        let left = item.left;
        for (let i=end; i>start; i--) {
            left -= distance(item.path[i],item.path[i-1]);
            if (left<=0) return i-1;
        }
        return start;
    }

    function prepare(old,item) {
        item.offset = old.offset;
        const from = [old.lat,old.lng], to = [item.lat,item.lng];
        const gap = distance(from,to);
        if (gap < 1 || gap > 1000 || old.shape !== item.shape) return;
        const route = [from,...item.path.slice(edge(old)+1,edge(item)+1),to];
        const lengths = [0];
        for (let i=1;i<route.length;i++) lengths.push(lengths[i-1]+distance(route[i-1],route[i]));
        const length = lengths[lengths.length-1];
        // Mismatched stop/shape data must not send an icon on a detour.
        if (length > gap*2+30) {
            route.splice(1,route.length-2);
            lengths.splice(1,lengths.length-1,gap);
        }
        item.motion = {route,lengths,angle:item.angle,duration:Math.min(2500,400+gap*10)};
        item.lat = old.lat;
        item.lng = old.lng;
        item.angle = old.angle;
    }

    function advance(item,elapsed) {
        if (!item.motion) return;
        const {route,lengths,duration,angle} = item.motion;
        if (elapsed>=duration) {
            [item.lat,item.lng] = route[route.length-1];
            item.angle = angle;
            delete item.motion;
            return;
        }
        const t = elapsed/duration;
        const metres = lengths[lengths.length-1]*t*t*(3-2*t);
        for (let i=1;i<route.length;i++) {
            const length = lengths[i]-lengths[i-1];
            if (!length || metres>lengths[i]) continue;
            const a = route[i-1], b = route[i];
            const fraction = (metres-lengths[i-1])/length;
            item.lat = a[0]+(b[0]-a[0])*fraction;
            item.lng = a[1]+(b[1]-a[1])*fraction;
            item.angle = Math.atan2((b[1]-a[1])*70300,(b[0]-a[0])*111200)*180/Math.PI;
            return;
        }
    }

    return {match,prepare,advance};
})();
