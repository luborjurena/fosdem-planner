const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const file = __dirname + '/../../main/assets/vehicle-motion.js';
const motion = vm.runInNewContext(fs.readFileSync(file, 'utf8') + '\nvehicleMotion');

const path = [[50.813,4.383],[50.814,4.383],[50.814,4.384]];
const stops = [{vertex:0},{vertex:1},{vertex:2}];
const first = {path,stops,shape:'a',line:'71',index:0,lat:50.813,lng:4.383,left:111,angle:0};
const next = {...first,index:1,lat:50.814,lng:4.384,left:0,angle:90,atStop:true};

test('a repeated report never makes a stationary vehicle move', () => {
    const item = {...first};
    motion.prepare(first,item);
    assert.equal(item.motion,undefined);
    motion.advance(item,20000);
    assert.equal(item.lat,first.lat);
});

test('moves through a bend to the new stop and stays there', () => {
    const item = {...next};
    motion.prepare(first,item);
    assert.equal(item.lat,first.lat);
    motion.advance(item,item.motion.duration/2);
    assert.ok(item.lat>first.lat && item.lat<next.lat);
    assert.equal(item.lng,first.lng);
    motion.advance(item,3000);
    motion.advance(item,60000);
    assert.equal(item.motion,undefined);
    assert.equal(item.lat,next.lat);
    assert.equal(item.lng,next.lng);
    assert.equal(item.angle,next.angle);
});

test('anonymous reports need one unambiguous match in both directions', () => {
    assert.equal(motion.match([first],[next],20).get(next),first);
    assert.equal(motion.match([first,{...first}],[next],20).size,0);
    assert.equal(motion.match([first],[next,{...next}],20).size,0);
    assert.equal(motion.match([next],[first],20).size,0);
});

test('a trip ID distinguishes two vehicles sharing the same stop', () => {
    const a = {...first,uuid:'a'}, b = {...first,uuid:'b'};
    const c = {...next,uuid:'b'}, d = {...next,uuid:'a'};
    const matches = motion.match([a,b],[c,d],20);
    assert.equal(matches.get(d),a);
    assert.equal(matches.get(c),b);
});
