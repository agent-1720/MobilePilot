import { createGateway } from '../../backend/gateway.mjs'
const handle = createGateway()
export default async (request) => handle(request, {
  OPENAI_API_KEY: Netlify.env.get('OPENAI_API_KEY'),
  MOBILEPILOT_TOKEN: Netlify.env.get('MOBILEPILOT_TOKEN')
})
export const config = {
  path: '/api/pilot/:operation',
  rateLimit: { windowLimit: 50, windowSize: 60, aggregateBy: ['ip'] }
}
