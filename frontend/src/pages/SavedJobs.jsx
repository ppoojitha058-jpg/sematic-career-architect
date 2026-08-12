import { useState, useEffect } from 'react';
import axios from 'axios';
import { Bookmark, Briefcase, MapPin, ExternalLink, Loader2, AlertCircle } from 'lucide-react';

export default function SavedJobs() {
  const [savedJobs, setSavedJobs] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    // For now, load recommended jobs as a placeholder
    // In a full implementation, this would call a dedicated /api/jobs/saved endpoint
    const fetchSaved = async () => {
      try {
        const response = await axios.get('/api/jobs/recommendations');
        setSavedJobs(response.data.filter(job => job.matchScore >= 70));
      } catch (err) {
        // silently fail
      } finally {
        setLoading(false);
      }
    };
    fetchSaved();
  }, []);

  if (loading) {
    return (
      <div className="min-h-[calc(100vh-140px)] flex items-center justify-center">
        <div className="text-center space-y-4">
          <Loader2 className="w-12 h-12 text-[#00D4FF] animate-spin mx-auto" />
          <p className="text-slate-400">Loading saved jobs...</p>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-[calc(100vh-140px)] p-4 md:p-8">
      <div className="max-w-6xl mx-auto space-y-8">
        <div className="text-center md:text-left space-y-2">
          <h1 className="text-4xl font-bold tracking-tight text-white sm:text-5xl">
            Saved <span className="neon-text">Jobs</span>
          </h1>
          <p className="text-slate-400 text-lg">
            Your bookmarked job opportunities with high skill match.
          </p>
        </div>

        {savedJobs.length === 0 ? (
          <div className="glass-card p-12 text-center">
            <Bookmark className="w-16 h-16 text-slate-600 mx-auto mb-4" />
            <h3 className="text-xl font-bold text-white mb-2">No Saved Jobs Yet</h3>
            <p className="text-slate-400 mb-6">Browse job recommendations and save the ones that match your career goals.</p>
            <a href="/jobs" className="inline-flex items-center gap-2 px-6 py-3 rounded-full bg-[#00D4FF] text-slate-950 font-bold hover:shadow-[0_0_20px_rgba(0,212,255,0.5)] transition-all">
              Browse Jobs
              <ExternalLink className="w-4 h-4" />
            </a>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {savedJobs.map((job, idx) => (
              <div key={idx} className="glass-card p-6 flex flex-col h-full group hover:border-[#00D4FF]/50 transition-all">
                <div className="flex justify-between items-start mb-4">
                  <div className="w-12 h-12 bg-[#00D4FF]/10 rounded-xl flex items-center justify-center text-[#00D4FF]">
                    <Briefcase className="w-6 h-6" />
                  </div>
                  <span className="px-4 py-1.5 rounded-full text-xs font-bold bg-green-500/10 text-green-400 border border-green-500/20">
                    {job.matchScore}% Match
                  </span>
                </div>
                <div className="flex-1 space-y-2 mb-6">
                  <h3 className="text-xl font-bold text-white leading-tight">{job.title}</h3>
                  <div className="flex items-center gap-4 text-slate-400 text-sm">
                    <span className="font-semibold text-slate-300">{job.company}</span>
                    <span className="flex items-center gap-1">
                      <MapPin className="w-3.5 h-3.5" />
                      {job.location}
                    </span>
                  </div>
                </div>
                <div className="flex justify-end pt-4 border-t border-white/5">
                  <a
                    href={job.redirectUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex items-center gap-2 px-6 py-2.5 rounded-full bg-white/5 text-white font-bold text-sm hover:bg-[#00D4FF] hover:text-slate-950 transition-all border border-white/10"
                  >
                    Apply
                    <ExternalLink className="w-4 h-4" />
                  </a>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
