import test from 'node:test'
import assert from 'node:assert/strict'
import handler, {config} from '../../netlify/functions/pilot.mjs'

test('deployed entry point accepts only configured credentials',async()=>{
  assert.equal(config.path,'/api/pilot/:operation')
  const r=()=>new Request('https://example.invalid/api/pilot/check',{method:'POST'})
  globalThis.Netlify={env:{get:()=>undefined}}
  assert.equal((await handler(r())).status,503)
  globalThis.Netlify.env.get=()=> 'A'.repeat(43)
  assert.equal((await handler(r())).status,401)
  delete globalThis.Netlify
})
