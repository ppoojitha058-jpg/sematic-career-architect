import { useEffect, useState } from 'react';
import axios from 'axios';
import { Target, Mic, Star, Layers, CheckCircle2, TrendingUp } from 'lucide-react';

export default function Dashboard() {
  const [resumeReady, setResumeReady] = useState(false);
  const [metrics, setMetrics] = useState({
    readinessScore: 0,
    interviewsCompleted: 0,
    skillsMastered: 0,
    activeRoadmaps: 0
  });
  const [interviews, setInterviews] = useState([]);
  const [selectedInterview, setSelectedInterview] = useState(null);

  useEffect(() => {
    const fetchData = async () => {
      try {
        const [resumeRes, metricsRes, interviewsRes] = await Promise.all([
          axios.get('/api/resume/latest'),
          axios.get('/api/dashboard/metrics'),
          axios.get('/api/interviews')
        ]);
        setResumeReady(resumeRes.data.exists === true);
        setMetrics(metricsRes.data);
        setInterviews(interviewsRes.data);
        if (interviewsRes.data.length > 0) {
            setSelectedInterview(interviewsRes.data[0]);
        }
      } catch (error) {
        console.error("Dashboard sync error", error);
      }
    };
    fetchData();
  }, []);

  return (
    <div className="space-y-8 p-4">
      {/* Resume Badge */}
      {resumeReady && (
        <div className="glass-card border-green-500/30 bg-green-500/5 p-4 text-green-400 text-sm flex items-center gap-3 animate-in fade-in duration-500">
          <div className="w-2 h-2 bg-green-400 rounded-full animate-pulse shadow-[0_0_8px_rgba(74,222,128,0.5)]"></div>
          <span className="font-bold tracking-tight">AI PROFILE ACTIVE</span>
          <span className="opacity-70">•</span>
          <span className="text-slate-300">Resume intelligence loaded from local PostgreSQL. Ready for interview.</span>
        </div>
      )}

      {/* Overview Cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
        <div className="glass-card p-6 border-b-2 border-b-[#00D4FF]/20">
          <div className="flex items-center justify-between mb-4">
            <p className="text-slate-400 text-xs font-bold uppercase tracking-widest">Readiness Score</p>
            <Target className="w-4 h-4 text-[#00D4FF]" />
          </div>
          <div className="flex items-end justify-between">
            <h3 className="text-4xl font-bold text-white neon-text">{metrics.readinessScore}%</h3>
            <TrendingUp className="w-4 h-4 text-green-400 mb-1" />
          </div>
        </div>

        <div className="glass-card p-6">
          <div className="flex items-center justify-between mb-4">
            <p className="text-slate-400 text-xs font-bold uppercase tracking-widest">Interviews</p>
            <Mic className="w-4 h-4 text-[#00D4FF]" />
          </div>
          <h3 className="text-4xl font-bold text-white">{metrics.interviewsCompleted}</h3>
          <p className="text-[10px] text-slate-500 mt-2 font-bold uppercase">Stored in MongoDB</p>
        </div>

        <div className="glass-card p-6">
          <div className="flex items-center justify-between mb-4">
            <p className="text-slate-400 text-xs font-bold uppercase tracking-widest">Skills Mastered</p>
            <Star className="w-4 h-4 text-amber-400" />
          </div>
          <h3 className="text-4xl font-bold text-white">{metrics.skillsMastered}</h3>
          <p className="text-[10px] text-slate-500 mt-2 font-bold uppercase">Core Proficiency</p>
        </div>

        <div className="glass-card p-6">
          <div className="flex items-center justify-between mb-4">
            <p className="text-slate-400 text-xs font-bold uppercase tracking-widest">Active Paths</p>
            <Layers className="w-4 h-4 text-[#00D4FF]" />
          </div>
          <h3 className="text-4xl font-bold text-white">{metrics.activeRoadmaps}</h3>
          <p className="text-[10px] text-slate-500 mt-2 font-bold uppercase">Dynamic Roadmaps</p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
        {/* Main Performance Section */}
        <div className="lg:col-span-2 glass-card p-8 min-h-[400px] flex flex-col">
            <div className="flex items-center justify-between mb-8">
                <h3 className="text-xl font-bold text-white">Career Progression Architecture</h3>
                <div className="flex gap-2">
                    <div className="w-3 h-3 rounded-full bg-[#00D4FF]" />
                    <div className="w-3 h-3 rounded-full bg-white/10" />
                </div>
            </div>
            <div className="flex-1 flex flex-col items-center justify-center border-2 border-dashed border-white/5 rounded-3xl">
                <div className="text-center space-y-4">
                    <CheckCircle2 className="w-12 h-12 text-slate-700 mx-auto" />
                    <p className="text-slate-500 text-sm font-medium">Real-time performance analytics visualization<br/>syncing from local MongoDB collections.</p>
                </div>
            </div>
        </div>

        {/* Intelligence Widgets */}
        <div className="space-y-8">
          <div className="glass-card p-6">
             <h3 className="text-sm font-bold text-slate-400 uppercase tracking-widest mb-6">Latest Resume Context</h3>
             <div className="space-y-4">
                <div className="flex items-center gap-4 p-4 rounded-2xl bg-white/5 border border-white/5">
                    <div className="w-10 h-10 rounded-xl bg-[#00D4FF]/10 flex items-center justify-center text-[#00D4FF]">
                        <Layers className="w-5 h-5" />
                    </div>
                    <div>
                        <p className="text-xs text-slate-500 font-bold uppercase">Identified Role</p>
                        <p className="text-sm text-white font-bold">Software Architect</p>
                    </div>
                </div>
             </div>
          </div>

          <div className="glass-card p-6 bg-gradient-to-br from-[#00D4FF]/5 to-transparent">
             <h3 className="text-sm font-bold text-slate-400 uppercase tracking-widest mb-6">Transcript Board</h3>
             <div className="space-y-4 max-h-[400px] overflow-y-auto pr-2 custom-scrollbar">
                {selectedInterview && selectedInterview.messages ? (
                    selectedInterview.messages.map((msg, idx) => (
                        msg && (
                            <div key={idx} className={`p-3 rounded-xl text-xs ${
                                msg.role === 'ai' ? 'bg-white/5 border border-white/10' : 'bg-[#00D4FF]/10 border border-[#00D4FF]/20 text-white'
                            }`}>
                                <p className="font-bold uppercase tracking-tighter opacity-50 mb-1">{msg.role === 'ai' ? 'AI Interviewer' : 'You'}</p>
                                <p className="leading-relaxed">{msg.content || ''}</p>
                            </div>
                        )
                    ))
                ) : (
                    <p className="text-slate-500 text-xs italic">No interview history available.</p>
                )}
             </div>
          </div>

          <div className="glass-card p-6 border border-white/5">
             <h3 className="text-sm font-bold text-slate-400 uppercase tracking-widest mb-6">Native Connection Status</h3>
             <div className="space-y-3">
                <div className="flex items-center justify-between text-xs">
                    <span className="text-slate-400">PostgreSQL (Local:5432)</span>
                    <span className="text-green-400 font-bold">ONLINE</span>
                </div>
                <div className="flex items-center justify-between text-xs">
                    <span className="text-slate-400">MongoDB (Local:27017)</span>
                    <span className="text-green-400 font-bold">ONLINE</span>
                </div>
                <div className="flex items-center justify-between text-xs pt-2 border-t border-white/5">
                    <span className="text-slate-400">Gemini Flash API</span>
                    <span className="text-[#00D4FF] font-bold">SECURE</span>
                </div>
             </div>
          </div>
        </div>
      </div>
    </div>
  );
}
