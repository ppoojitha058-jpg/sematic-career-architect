import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import ReactFlow, { Background, Controls, MiniMap, ReactFlowProvider } from 'reactflow';
import 'reactflow/dist/style.css';
import { ArrowLeft, Loader2, Compass } from 'lucide-react';

const typeStyles = {
  'prerequisite': { background: 'rgba(0, 212, 255, 0.1)', color: '#00D4FF', border: '1px solid #00D4FF', boxShadow: '0 0 10px rgba(0, 212, 255, 0.3)' },
  'must-learn':   { background: 'rgba(255, 255, 255, 0.05)', color: '#FFFFFF', border: '1px solid rgba(255, 255, 255, 0.2)' },
  'advanced':     { background: 'rgba(167, 139, 250, 0.1)', color: '#A78BFA', border: '1px solid #A78BFA' },
  default:        { background: 'rgba(30, 41, 59, 0.6)', color: '#CBD5E1', border: '1px solid rgba(255, 255, 255, 0.1)' }
};

const getNodeStyle = (type) => ({
  ...typeStyles[type?.toLowerCase()] || typeStyles.default,
  borderRadius: '12px',
  padding: '10px',
  fontSize: '12px',
  fontWeight: '600',
  width: 280,
  textAlign: 'center'
});

const buildGraph = (roadmap) => {
  const nodes = (roadmap?.roadmap ?? []).flatMap((phase, phaseIndex) =>
    (phase.items ?? []).map((item, itemIndex) => ({
      id: item.id || `phase-${phaseIndex}-item-${itemIndex}`,
      data: {
        label: (
          <div className="space-y-1">
            <div className="text-[10px] uppercase tracking-widest opacity-50">{phase.phase}</div>
            <div className="font-bold">{item.label}</div>
            <div className="text-[9px] font-normal opacity-70 line-clamp-2">{item.description}</div>
          </div>
        )
      },
      position: { x: phaseIndex * 380, y: itemIndex * 170 },
      style: getNodeStyle(item.type)
    }))
  );

  const edges = (roadmap?.edges ?? []).map((edge, idx) => ({
    id: edge.id || `edge-${idx}`,
    source: edge.from,
    target: edge.to,
    animated: true,
    style: { stroke: '#00D4FF', strokeWidth: 2 }
  }));

  return { nodes, edges };
};

export default function RoadmapDetail() {
  const { skillId } = useParams();
  const [roadmap, setRoadmap] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const navigate = useNavigate();
  const selectedSkill = decodeURIComponent(skillId || '');

  const loadRoadmap = async () => {
    setLoading(true);
    setError(null);
    try {
      const token = localStorage.getItem('token');
      const headers = token ? { Authorization: `Bearer ${token}` } : {};
      const response = await fetch(
        `${window.location.origin}/api/roadmap/${encodeURIComponent(selectedSkill)}`,
        { headers }
      );
      if (!response.ok) throw new Error(`API returned ${response.status}`);
      const data = await response.json();
      setRoadmap(data);
    } catch (err) {
      console.error('Failed to load roadmap', err);
      setError('Unable to generate roadmap. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { loadRoadmap(); }, [selectedSkill]);

  const graph = useMemo(() => {
    if (!roadmap) return { nodes: [], edges: [] };
    return buildGraph(roadmap);
  }, [roadmap]);

  return (
    <div className="min-h-[calc(100vh-140px)] p-4 md:p-8">
      <div className="max-w-7xl mx-auto space-y-8">
        <button
          onClick={() => navigate('/roadmap')}
          className="group inline-flex items-center gap-2 rounded-full border border-white/10 px-6 py-2 text-sm text-slate-400 hover:border-[#00D4FF]/50 hover:text-white transition-all bg-white/5 backdrop-blur-md"
        >
          <ArrowLeft className="w-4 h-4 group-hover:-translate-x-1 transition-transform" /> Back to Architect
        </button>

        <div className="glass-card p-8 relative overflow-hidden">
          <div className="absolute top-0 right-0 p-8 opacity-10">
            <Compass className="w-32 h-32 text-[#00D4FF]" />
          </div>

          <div className="mb-10 relative z-10">
            <h1 className="text-4xl font-bold text-white mb-3">
              <span className="neon-text">{selectedSkill}</span> Curriculum
            </h1>
            <p className="text-slate-400 text-lg max-w-2xl leading-relaxed">
              {roadmap?.description || "A professional-grade path from beginner to advanced."}
            </p>
          </div>

          {loading && (
            <div className="flex min-h-[500px] flex-col items-center justify-center gap-6">
              <div className="relative">
                <Loader2 className="h-16 w-16 animate-spin text-[#00D4FF]" />
                <div className="absolute inset-0 blur-xl bg-[#00D4FF]/20 animate-pulse" />
              </div>
              <div className="text-center">
                <div className="text-white text-xl font-bold mb-1">Architecting Path...</div>
                <p className="text-slate-500 text-sm">Mapping prerequisites and milestones for {selectedSkill}</p>
              </div>
            </div>
          )}

          {error && (
            <div className="glass-card border-rose-500/50 bg-rose-500/5 p-12 text-center">
              <p className="text-rose-200 text-lg mb-6 font-medium">{error}</p>
              <button
                onClick={loadRoadmap}
                className="px-8 py-3 rounded-full bg-rose-500 text-white font-bold hover:shadow-[0_0_20px_rgba(239,68,68,0.4)] transition-all"
              >
                Retry Generation
              </button>
            </div>
          )}

          {!loading && !error && graph.nodes.length > 0 && (
            <>
              <div className="h-[720px] rounded-[32px] overflow-hidden border border-white/5 bg-slate-950/50 backdrop-blur-sm relative">
                <ReactFlowProvider>
                  <ReactFlow
                    nodes={graph.nodes}
                    edges={graph.edges}
                    fitView
                    attributionPosition="bottom-left"
                    nodesDraggable={true}
                    nodesConnectable={false}
                  >
                    <Background color="#1e293b" gap={24} size={1} />
                    <MiniMap
                      nodeColor={(n) => n.style?.background || '#00D4FF'}
                      maskColor="rgba(11, 17, 32, 0.7)"
                      className="!bg-slate-900 !rounded-xl !border !border-white/10"
                      zoomable
                      pannable
                    />
                    <Controls className="!bg-slate-900 !border !border-white/10 !rounded-xl overflow-hidden" />
                  </ReactFlow>
                </ReactFlowProvider>

                <div className="absolute bottom-6 left-6 flex gap-4 pointer-events-none">
                  <div className="flex items-center gap-2 bg-slate-900/80 backdrop-blur-md border border-white/10 px-3 py-1.5 rounded-full text-[10px] font-bold uppercase tracking-wider">
                    <span className="w-2 h-2 rounded-full bg-[#00D4FF] shadow-[0_0_8px_#00D4FF]" /> Foundation
                  </div>
                  <div className="flex items-center gap-2 bg-slate-900/80 backdrop-blur-md border border-white/10 px-3 py-1.5 rounded-full text-[10px] font-bold uppercase tracking-wider">
                    <span className="w-2 h-2 rounded-full bg-white/20 border border-white/50" /> Core Proficiency
                  </div>
                  <div className="flex items-center gap-2 bg-slate-900/80 backdrop-blur-md border border-white/10 px-3 py-1.5 rounded-full text-[10px] font-bold uppercase tracking-wider">
                    <span className="w-2 h-2 rounded-full bg-[#A78BFA] shadow-[0_0_8px_#A78BFA]" /> Advanced
                  </div>
                </div>
              </div>

              {/* Phase summary cards below the graph */}
              <div className="mt-8 grid grid-cols-1 md:grid-cols-3 gap-6">
                {(roadmap?.roadmap ?? []).map((phase, idx) => (
                  <div key={idx} className="glass-card p-6 space-y-3">
                    <h3 className="text-sm font-bold text-[#00D4FF] uppercase tracking-widest">{phase.phase}</h3>
                    <ul className="space-y-2">
                      {(phase.items ?? []).map((item, i) => (
                        <li key={i} className="flex items-start gap-2 text-xs text-slate-300">
                          <span className="mt-1 w-1.5 h-1.5 rounded-full bg-[#00D4FF] flex-shrink-0" />
                          <div>
                            <span className="font-semibold">{item.label}</span>
                            {item.description && <p className="text-slate-500 mt-0.5">{item.description}</p>}
                          </div>
                        </li>
                      ))}
                    </ul>
                  </div>
                ))}
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
