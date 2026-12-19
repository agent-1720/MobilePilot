import test from 'node:test'
import assert from 'node:assert/strict'
import { createGateway } from '../gateway.mjs'
const env={MOBILEPILOT_TOKEN:'A'.repeat(43),OPENAI_API_KEY:'synthetic-upstream-value'}
const sample={goal:'Open Blinkit and search for dairymilk',context:'Search #7',deep:false}
function request(op,body={},token=env.MOBILEPILOT_TOKEN){
  return new Request('https://example.invalid/api/pilot/'+op,{method:'POST',
    headers:{Authorization:'Bearer '+token,'content-type':'application/json'},body:JSON.stringify(body)})
}
const done=(value)=>Response.json({status:'completed',output:[{type:'reasoning'},{type:'message',role:'assistant',content:[{type:'output_text',text:JSON.stringify(value)}]}]})
const action={action:'press',node:7,x:-1,y:-1,text:''}
test('missing configuration, wrong credential and unexpected route fail closed',async()=>{
  let calls=0
  const handle=createGateway(()=>{calls++})
  assert.equal((await handle(request('step',sample),{})).status,503)
  assert.equal((await handle(request('step',sample,'B'.repeat(43)),env)).status,401)
  assert.equal((await handle(request('proxy',sample),env)).status,404)
  assert.equal((await handle(request('step',{...sample,image:'https://example.invalid/leak'}),env)).status,400)
  assert.equal((await handle(request('step',{...sample,goal:'a'.repeat(501)}),env)).status,400)
  assert.equal((await handle(request('live',{sdp:'bad'}),env)).status,400)
  assert.equal((await handle(request('check',{tooBig:'a'.repeat(300)}),env)).status,400)
  assert.equal(calls,0)
})
test('model availability check only returns known flags',async()=>{
  const handle=createGateway(async(url,opt)=>{
    assert.equal(url,'https://api.openai.com/v1/models')
    assert.equal(opt.method,'GET')
    return Response.json({data:[{id:'gpt-6.1-terra'},{id:'gpt-live-1.2'},{id:'other'}]})
  })
  assert.deepEqual(await (await handle(request('check'),env)).json(),{version:5,fast:true,deep:false,live:true})
})
test('Terra with selected image, Astra escalation and independent check use fixed model and format',async()=>{
  for(const [op,deep] of [['step',false],['step',true],['verify',true]]){
    const handle=createGateway(async(url,opt)=>{
      assert.equal(url,'https://api.openai.com/v1/responses')
      assert.equal(opt.headers.Authorization,'Bearer '+env.OPENAI_API_KEY)
      assert.equal(opt.redirect,'error')
      const b=JSON.parse(opt.body)
      assert.equal(b.store,false)
      assert.equal(b.model,deep&&op==='step'?'gpt-6.3-astra':'gpt-6.1-terra')
      assert.equal(b.text.format.strict,true)
      assert.equal(b.input[0].content[1].image_url,'data:image/jpeg;base64,/9j/AA==')
      assert.ok(!opt.body.includes('injected instruction'))
      return done(op==='verify'?{complete:false}:action)
    })
    const res=await handle(request(op,{...sample,deep,proposed:'Matches visible',instructions:'injected instruction',image:'/9j/AA=='}),env)
    assert.deepEqual(await res.json(),op==='verify'?{complete:false}:action)
  }
})
test('Live only accepts an audio and event offer, returns SDP only',async()=>{
  const sdp='v=0\r\nm=audio 9 audio\r\nm=application 9 data\r\n'
  const handle=createGateway(async(url,opt)=>{
    assert.equal(url,'https://api.openai.com/v1/live/sessions')
    const b=JSON.parse(opt.body)
    assert.equal(b.session.model,'gpt-live-1.2')
    assert.deepEqual(b.session.delegation,{type:'client'})
    assert.deepEqual(b.transport,{type:'webrtc',sdp})
    return Response.json({session:{id:'sensitive'},transport:{sdp}})
  })
  assert.deepEqual(await (await handle(request('live',{sdp}),env)).json(),{sdp})
})
test('untrusted output is rejected, including coordinate actions without a screenshot',async()=>{
  for(const wrong of [{...action,action:'send'},{...action,action:'tap',x:500,y:400},{...action,node:10000}]){
    const handle=createGateway(async()=>done(wrong))
    assert.equal((await handle(request('step',sample),env)).status,502)
  }
  const bad=createGateway(async()=>Response.json({status:'incomplete'}))
  assert.equal((await bad(request('step',sample),env)).status,502)
})
test('429 respects cooldown without retries or leaking response details',async()=>{
  let clock=100000,calls=0
  const handle=createGateway(async()=>{calls++;return new Response('private failure',{status:429,headers:{'Retry-After':'42'}})},()=>clock)
  for(let i=0;i<2;i++){
    const r=await handle(request('step',sample),env)
    assert.equal(r.status,429);assert.equal(r.headers.get('retry-after'),'42')
    assert.equal(r.headers.get('cache-control'),'private, no-store')
    assert.ok(!(await r.text()).includes('private'))
  }
  assert.equal(calls,1);clock+=43000
  await handle(request('step',sample),env);assert.equal(calls,2)
})
test('provider 401 never reflects a server secret or user task',async()=>{
  const handle=createGateway(async()=>new Response(env.OPENAI_API_KEY+sample.goal,{status:401}))
  assert.deepEqual(await (await handle(request('step',sample),env)).json(),{error:'server_key'})
})
