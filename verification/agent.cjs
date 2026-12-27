// Exercise the packaged SDK including its actual multi-turn request serialization.
const assert=require('node:assert/strict');
global.window=global;
let turns=0,done=false;
window.prompt=(kind,value)=>{
  if(kind==='failed')throw Error('SDK failed');
  const data=JSON.parse(value);
  if(kind==='tool'){assert.equal(data.name,'inspect');return '{"clips":2}';}
  if(kind==='done'){assert.equal(data,'Ready');done=true;return 'ok';}
  assert.equal(kind,'request');
  assert.equal(data.tools[0].functionDeclarations.length,17);
  assert(!value.includes('native-transport'));
  if(turns++){
    assert.equal(data.contents[1].parts[0].thoughtSignature,'YWJj');
    assert.equal(data.contents[2].parts[0].functionResponse.response.clips,2);
  }
  const part=turns<12?{functionCall:{name:'inspect',args:{first:1}},thoughtSignature:'YWJj'}:{text:'Ready'};
  return JSON.stringify({candidates:[{content:{role:'model',parts:[part]},finishReason:'STOP'}]});
};
require('../app/src/main/assets/genai.js');
require('../app/src/main/assets/director.js');
direct({model:'gemini-test',prompt:'inspect',context:{limits:{zoom:1},ranges:'test',titles:'test'}})
 .then(()=>{assert(done);assert.equal(turns,12);console.log('SDK multi-turn test passed');});
