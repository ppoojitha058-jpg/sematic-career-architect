import { useState, useEffect } from 'react';
import axios from 'axios';
import { Target, AlertCircle, TrendingUp, Loader2, Zap } from 'lucide-react';

export default function SkillGap() {
  const [analysis, setAnalysis] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    const fetchSkillGap = async () => {
      try {
        const resumeRes = await axios.get('/api/resume/data');
        const resume = resumeRes.data;
        if (resume) {
          setAnalysis({
            role: resume.role || 'Software Engineer',
            topSkills: resume.topSkills ? resume.topSkills.split(', ') : [],
            missingSkills: resume.missingSkills ? resume.missingSkills.split(', ') : [],
            gapScore: resume.missingSkills ? Math.max(0, 100 - (resume.missingSkills.split(', ').length * 10)) : 100,
          });
        }
      } catch (err) {
        if (err.response?.status !== 404) {
          setError('Upload a resume first to see your skill gap analysis.');
        } else {
          setError('No resume found. Upload your resume on the Resume Analyzer page to get started.');
        }
      } finally {
        setLoading(false);
      }
    };
    fetchSkillGap();
  }, []);

  if (loading) {
    return (
      <div className="min-h-[calc(100vh-140px)] flex items-center justify-center">
        <div className="text-center space-y-4">
          <Loader2 className="w-12 h-12 text-[#00D4FF] animate-spin mx-auto" />
          <p className="text-slate-400">Analyzing skill gaps...</p>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="min-h-[calc(100vh-140px)] flex items-center justify-center p-4">
        <div className="glass-card p-12 text-center max-w-lg">
          <AlertCircle className="w-16 h-16 text-amber-400 mx-auto mb-4" />
          <h2 className="text-2xl font-bold text-white mb-3">No Resume Data</h2>
          <p className="text-slate-400">{error}</p>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-[calc(100vh-140px)] p-4 md:p-8">
      <div className="max-w-6xl mx-auto space-y-8">
        <div className="text-center md:text-left space-y-2">
          <h1 className="text-4xl font-bold tracking-tight text-white sm:text-5xl">
            Skill <span className="neon-text">Gap</span> Detector
          </h1>
          <p className="text-slate-400 text-lg">
            AI-powered analysis of your skill gaps based on your resume and target role.
          </p>
        </div>

        {analysis && (
          <>
            {/* Gap Score Card */}
            <div className="glass-card p-8">
              <div className="flex items-center justify-between mb-6">
                <div>
                  <h3 className="text-xl font-bold text-white">{analysis.role}</h3>
                  <p className="text-sm text-slate-400">Target Role Readiness</p>
                </div>
                <div className="flex items-center gap-3">
                  <div className={`text-4xl font-bold ${analysis.gapScore >= 70 ? 'text-green-400' : analysis.gapScore >= 40 ? 'text-amber-400' : 'text-rose-400'}`}>
                    {analysis.gapScore}%
                  </div>
                  <TrendingUp className={`w-6 h-6 ${analysis.gapScore >= 70 ? 'text-green-400' : 'text-amber-400'}`} />
                </div>
              </div>
              <div className="w-full bg-white/5 rounded-full h-3">
                <div
                  className={`h-3 rounded-full transition-all duration-500 ${
                    analysis.gapScore >= 70 ? 'bg-green-500' : analysis.gapScore >= 40 ? 'bg-amber-500' : 'bg-rose-500'
                  }`}
                  style={{ width: `${analysis.gapScore}%` }}
                />
              </div>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-8">
              {/* Current Skills */}
              <div className="glass-card p-6">
                <div className="flex items-center gap-2 mb-6">
                  <Zap className="w-5 h-5 text-green-400" />
                  <h3 className="font-bold text-white uppercase tracking-tight">Current Skills</h3>
                </div>
                <div className="flex flex-wrap gap-2">
                  {analysis.topSkills.map((skill, idx) => (
                    <span key={idx} className="bg-green-500/10 text-green-300 text-sm px-4 py-1.5 rounded-xl border border-green-500/20">
                      {skill}
                    </span>
                  ))}
                  {analysis.topSkills.length === 0 && (
                    <p className="text-slate-500 text-sm italic">No skills identified yet.</p>
                  )}
                </div>
              </div>

              {/* Missing Skills */}
              <div className="glass-card p-6">
                <div className="flex items-center gap-2 mb-6">
                  <Target className="w-5 h-5 text-rose-400" />
                  <h3 className="font-bold text-white uppercase tracking-tight">Missing Skills</h3>
                </div>
                <div className="flex flex-wrap gap-2">
                  {analysis.missingSkills.map((skill, idx) => (
                    <span key={idx} className="bg-rose-500/10 text-rose-200 text-sm px-4 py-1.5 rounded-xl border border-rose-500/20">
                      {skill}
                    </span>
                  ))}
                  {analysis.missingSkills.length === 0 && (
                    <p className="text-green-400 text-sm font-medium">No skill gaps detected - great job!</p>
                  )}
                </div>
              </div>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
