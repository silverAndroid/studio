import { useState } from 'react'

function App() {
  const [messages, setMessages] = useState<{ role: string, content: string }[]>([])
  const [input, setInput] = useState('')
  const [loading, setLoading] = useState(false)

  const handleSend = async () => {
    if (!input.trim()) return
    setMessages(prev => [...prev, { role: 'user', content: input }])
    setInput('')
    setLoading(true)

    // Simulate orchestration call
    setTimeout(() => {
      setMessages(prev => [...prev, {
        role: 'assistant',
        content: `I have drafted a spec and triggered the Orchestrator for Linear ticket SYM-123. \n\nhermes-agent is now provisioning a workspace and will use TDD.`
      }])
      setLoading(false)
    }, 1500)
  }

  return (
    <div className="p-8 h-screen bg-gray-50 flex flex-col items-center">
      <div className="w-full max-w-4xl flex-1 flex flex-col">
        <h1 className="text-3xl font-bold mb-4">Symphony Builder</h1>
        <p className="mb-4 text-gray-600">Phase 1: Describe your app, and I will scaffold the projects and notify the Orchestrator.</p>

        <div className="flex-1 bg-white p-4 rounded-lg shadow flex flex-col min-h-0">
          <div className="flex-1 overflow-y-auto mb-4 space-y-4">
            {messages.map((m, i) => (
              <div key={i} className={`p-3 rounded-lg w-3/4 ${m.role === 'user' ? 'bg-blue-100 ml-auto' : 'bg-gray-100 mr-auto'}`}>
                <span className="font-bold text-sm block mb-1">{m.role === 'user' ? 'You' : 'Builder AI'}</span>
                {m.content}
              </div>
            ))}
            {loading && <div className="text-gray-500 italic">Thinking and Scaffolding...</div>}
          </div>
          <div className="flex gap-2 shrink-0">
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && handleSend()}
              className="flex-1 border p-2 rounded"
              placeholder="Describe the app you want to build..."
              disabled={loading}
            />
            <button onClick={handleSend} disabled={loading} className="bg-blue-500 text-white px-4 py-2 rounded font-semibold disabled:bg-blue-300">
              Send
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}

export default App
