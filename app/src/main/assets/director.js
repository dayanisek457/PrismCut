/* The host accepts only the generateContent body. The API key never enters JS. */
(() => {
  const host = (kind,data) => {
    const value = window.prompt(kind,JSON.stringify(data));
    if (!value) throw Error('Stopped');
    return value;
  };
  globalThis.fetch = async (input,init) => {
    if (init?.method !== 'POST' || !String(input).endsWith(':generateContent')) throw Error('Invalid request');
    const data=host('request',JSON.parse(init.body));
    return new Response(data,{status:200,headers:{'Content-Type':'application/json'}});
  };
  const integer=description=>({type:'INTEGER',description});
  const tool=(name,description,properties,required=Object.keys(properties))=>({
    name,description,parameters:{type:'OBJECT',properties,required}
  });
  const ms=integer('Absolute timeline milliseconds'),clip=integer('One-based clip number');
  window.direct=async ({model,prompt,context})=>{
    const fns=[
      tool('inspect','Inspect current draft and up to 20 clips from first. Use to check changes.',{first:integer('First clip number, usually 1')}),
      tool('adjust','Set one clip parameter. Every value is absolute. '+context.ranges,{
        clip,parameter:{type:'STRING',enum:Object.keys(context.limits)},value:integer('Value in the allowed range')}),
      tool('split','Split a shot at absolute time. Later clip numbers shift.',{ms}),
      tool('title','Add an animated text overlay. '+context.titles,{text:{type:'STRING'},start:ms,end:ms,style:integer('Style index')}),
      tool('marker','Add a timeline marker.',{ms}),
      tool('canvas','Choose framing for the whole edit.',{ratio:{type:'STRING',enum:['16:9','9:16','1:1','4:5','4:3','3:2']}})
    ];
    try{
      const ai=new window.GoogleGenAI({apiKey:'native-transport'});
      const contents=[{role:'user',parts:[{text:prompt}]}];
      const config={tools:[{functionDeclarations:fns}],maxOutputTokens:4096,
        systemInstruction:'You are PrismCut’s edit agent. Work on a private draft. Inspect first, use tools to make requested edits, verify with inspect, and briefly summarize in the user language. Work within 8 turns and 32 calls. Batch independent calls together. Never invent results or claim to see footage. If a tool reports an error, adapt. Do not change unrelated settings. Offer advice if asked. No network, file or export tools.'};
      for(let turn=0;turn<8;turn++){
        const reply=await ai.models.generateContent({model,contents,config});
        const content=reply.candidates?.[0]?.content;
        if(!content?.parts?.length) throw Error('Empty response');
        contents.push(content); // Preserve thought signatures on the complete model turn.
        const responses=[];
        for(const part of content.parts){
          const call=part.functionCall;
          if(!call)continue;
          const response=JSON.parse(host('tool',{name:call.name,args:call.args||{}}));
          responses.push({functionResponse:{name:call.name,...(call.id?{id:call.id}:{}),response}});
        }
        if(!responses.length){host('done',reply.text || 'Review draft');return;}
        contents.push({role:'user',parts:responses});
      }
      host('done','Turn limit reached. Review the partial draft.');
    }catch(error){window.prompt('failed','');}
  };
})();
