import { useState, useEffect } from 'react';
import axios from 'axios';
import { Briefcase, MapPin, ExternalLink, Target, AlertCircle, Loader2, RefreshCw } from 'lucide-react';

// Strip HTML tags from API response text to prevent XSS
function stripHtml(html) {
  if (!html) return '';
  const div = document.createElement('div');
  div.textContent = html;
  return div.innerHTML;
}

export default function Jobs() {
  const [jobs, setJobs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [debugInfo, setDebugInfo] = useState('');

  const fetchJobs = async () => {
    setLoading(true);
    setError(null);
    setDebugInfo('');
    
    try {
      // Check if token exists
      const token = localStorage.getItem('token');
      if (!token) {
        setError("Please log in first to see job recommendations.");
        setDebugInfo("No token found in localStorage");
        setLoading(false);
        return;
      }

      console.log('Fetching jobs with token:', token.substring(0, 20) + '...');
      
      const response = await axios.get(`${window.location.origin}/api/jobs/recommendations`, {
        headers: { Authorization: `Bearer ${token}` }
      });
      
      console.log('Jobs response:', response.data);
      setJobs(response.data || []);
      
      if (!response.data || response.data.length === 0) {
        setDebugInfo("API returned empty results. The Adzuna API might have no matching jobs for your skills.");
      }
    } catch (err) {
      console.error('Jobs fetch error:', err);
      const status = err.response?.status;
      const msg = err.response?.data?.message || err.message;
      setError(`Failed to fetch jobs (Status: ${status || 'Unknown'}). ${msg}`);
      setDebugInfo(`Error: ${JSON.stringify(err.response?.data || err.message)}`);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchJobs();
  }, []);

  return (
    <div className="min-h-[calc(100vh-140px)] p-4 md:p-8">
      <div className="max-w-7xl mx-auto space-y-8">
        <div className="text-center md:text-left space-y-2">
            <h1 className="text-4xl font-bold tracking-tight text-white sm:text-5xl">
              Market <span className="neon-text">Link</span>
            </h1>
            <p className="text-slate-400 text-lg">
              Live job matches from Adzuna based on your AI-extracted skill profile.
            </p>
        </div>

        {loading && (
            <div className="flex flex-col items-center justify-center py-24 text-[#00D4FF]">
                <Loader2 className="w-16 h-16 animate-spin mb-6" />
                <p className="text-white text-xl font-bold">Scanning Global Markets...</p>
                <p className="text-slate-500 mt-2">Matching your core competencies with live open roles.</p>
            </div>
        )}

        {error && (
            <div className="glass-card p-12 text-center border-rose-500/20">
                <AlertCircle className="w-16 h-16 text-rose-500 mx-auto mb-4" />
                <p className="text-white text-xl font-bold mb-2">{error}</p>
                <p className="text-slate-500 text-sm mb-4">{debugInfo}</p>
                <button 
                  onClick={fetchJobs}
                  className="inline-flex items-center gap-2 px-6 py-2 rounded-full bg-[#00D4FF] text-slate-900 font-bold hover:bg-[#00D4FF]/80 transition"
                >
                  <RefreshCw className="w-4 h-4" /> Retry
                </button>
            </div>
        )}

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {!loading && jobs.map((job, idx) => (
                <div key={idx} className="glass-card p-6 flex flex-col h-full group hover:border-[#00D4FF]/50 transition-all">
                    <div className="flex justify-between items-start mb-4">
                        <div className="w-12 h-12 bg-[#00D4FF]/10 rounded-xl flex items-center justify-center text-[#00D4FF]">
                            <Briefcase className="w-6 h-6" />
                        </div>
                        <div className={`px-4 py-1.5 rounded-full text-xs font-bold flex items-center gap-2 ${
                            job.matchScore >= 70 ? 'bg-green-500/10 text-green-400 border border-green-500/20' : 'bg-[#00D4FF]/10 text-[#00D4FF] border border-[#00D4FF]/20 neon-glow'
                        }`}>
                            <Target className="w-3.5 h-3.5" />
                            {job.matchScore}% Match
                        </div>
                    </div>

                    <div className="flex-1 space-y-2 mb-6">
                        <h3 className="text-xl font-bold text-white group-hover:neon-text transition-colors leading-tight">{stripHtml(job.title)}</h3>
                        <div className="flex items-center gap-4 text-slate-400 text-sm">
                            <span className="font-semibold text-slate-300">{job.company}</span>
                            <span className="flex items-center gap-1">
                                <MapPin className="w-3.5 h-3.5" />
                                {job.location}
                            </span>
                        </div>
                        <p className="text-slate-500 text-sm line-clamp-3 mt-4">{stripHtml(job.description)}</p>
                    </div>

                    <div className="flex items-center justify-between mt-auto pt-6 border-t border-white/5">
                        <div className="relative group/gap">
                            {job.matchScore < 70 && (
                                <div className="flex items-center gap-2 text-rose-400 cursor-help">
                                    <AlertCircle className="w-4 h-4" />
                                    <span className="text-[10px] font-bold uppercase tracking-widest">Skill Gap</span>
                                    
                                    <div className="absolute bottom-full left-0 mb-4 w-48 p-4 glass-card border-rose-500/30 text-rose-100 text-xs opacity-0 group-hover/gap:opacity-100 transition-opacity pointer-events-none z-20">
                                        You are missing <strong>{Math.floor((100 - job.matchScore) / 10)}</strong> key skills. Check your Roadmap for a mastery path.
                                    </div>
                                </div>
                            )}
                        </div>
                        
                        <a 
                            href={job.redirectUrl} 
                            target="_blank" 
                            rel="noopener noreferrer"
                            className="inline-flex items-center gap-2 px-6 py-2.5 rounded-full bg-white/5 text-white font-bold text-sm hover:bg-[#00D4FF] hover:text-slate-950 transition-all border border-white/10"
                        >
                            Quick Apply
                            <ExternalLink className="w-4 h-4" />
                        </a>
                    </div>
                </div>
            ))}
        </div>
        
        {!loading && !error && jobs.length === 0 && (
            <div className="text-center py-24 glass-card">
                <Briefcase className="w-16 h-16 text-slate-600 mx-auto mb-4" />
                <p className="text-slate-400 text-lg mb-2">No jobs found for your profile.</p>
                <p className="text-slate-500 text-sm mb-4">{debugInfo || "Try uploading a resume or checking your skills."}</p>
                <button 
                  onClick={fetchJobs}
                  className="inline-flex items-center gap-2 px-6 py-2 rounded-full bg-[#00D4FF] text-slate-900 font-bold hover:bg-[#00D4FF]/80 transition"
                >
                  <RefreshCw className="w-4 h-4" /> Retry Search
                </button>
            </div>
        )}
      </div>
    </div>
  );
}
