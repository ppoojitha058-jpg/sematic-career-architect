import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import { UploadCloud, FileText, CheckCircle, Loader2, Target, AlertCircle, Rocket, Play } from 'lucide-react';

export default function ResumeAnalyzer() {
  const [file, setFile] = useState(null);
  const [loading, setLoading] = useState(false);
  const [analysis, setAnalysis] = useState(null);
  const [resumeReady, setResumeReady] = useState(false);
  const [checkingResume, setCheckingResume] = useState(true);
  const navigate = useNavigate();

  useEffect(() => {
    const checkResume = async () => {
      try {
        const response = await axios.get('/api/resume/data');
        if (response.data) {
          const data = response.data;
          setAnalysis({
            role: data.role,
            topSkills: data.topSkills ? data.topSkills.split(', ') : [],
            missingSkills: data.missingSkills ? data.missingSkills.split(', ') : [],
            suggestions: ["Continue your preparation with the AI Interviewer based on this resume."]
          });
          setResumeReady(true);
        }
      } catch (error) {
        setResumeReady(false);
      } finally {
        setCheckingResume(false);
      }
    };
    checkResume();
  }, []);

  const handleFileUpload = async (event) => {
    const selectedFile = event.target.files[0];
    if (!selectedFile) return;
    
    setFile(selectedFile);
    setLoading(true);
    setAnalysis(null);

    const formData = new FormData();
    formData.append('file', selectedFile);

    try {
      const response = await axios.post('/api/resume/upload', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });
      setAnalysis(response.data);
      setResumeReady(true);
    } catch (error) {
      console.error('Error uploading file:', error);
      alert('Failed to parse resume.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-[calc(100vh-140px)] flex flex-col items-center justify-center p-4">
      
      <div className="max-w-4xl w-full space-y-8">
          <div className="text-center space-y-2">
            <h1 className="text-4xl font-bold tracking-tight text-white sm:text-5xl">
              Resume <span className="neon-text">Intelligence</span>
            </h1>
            <p className="text-slate-400 text-lg">
              Powered by Apache Tika & Gemini Flash for real-time recruiter-level analysis.
            </p>
          </div>

          <label className="block glass-card p-12 hover:border-[#00D4FF]/50 transition-all cursor-pointer group relative overflow-hidden">
              <div className="absolute inset-0 bg-gradient-to-br from-[#00D4FF]/5 to-transparent opacity-0 group-hover:opacity-100 transition-opacity" />
              <UploadCloud className="w-16 h-16 text-[#00D4FF] mx-auto mb-4 group-hover:scale-110 transition-transform" />
              <h3 className="text-xl font-bold text-white mb-2">Upload your Resume</h3>
              <p className="text-slate-400 mb-6">Drag and drop your PDF file here, or click to browse</p>
              <input type="file" accept="application/pdf" className="hidden" onChange={handleFileUpload} />
              <div className="inline-flex items-center justify-center px-8 py-3 rounded-full bg-[#00D4FF] text-slate-950 font-bold hover:shadow-[0_0_20px_rgba(0,212,255,0.5)] transition-all">
                  Select PDF File
              </div>
          </label>

          {loading && (
              <div className="flex flex-col items-center justify-center py-10 text-[#00D4FF]">
                  <Loader2 className="w-12 h-12 animate-spin mb-4" />
                  <p className="text-white text-lg font-semibold">Analyzing with Recruit-AI Context...</p>
                  <p className="text-slate-400 text-sm mt-2">Extracting skills, parsing architecture, and identifying gaps.</p>
              </div>
          )}

          {analysis && !loading && (
          <div className="glass-card p-8 animate-in fade-in slide-in-from-bottom-4 duration-500">
             <div className="flex items-center space-x-4 mb-8 pb-6 border-b border-white/10">
                 <div className="w-14 h-14 bg-[#00D4FF]/20 rounded-2xl flex items-center justify-center text-[#00D4FF] neon-glow">
                    <FileText className="w-8 h-8" />
                 </div>
                 <div>
                     <h4 className="text-xl font-bold text-white">{analysis.role || "Software Architect"}</h4>
                     <p className="text-sm text-[#00D4FF] font-medium uppercase tracking-wider">Identified Professional Persona</p>
                 </div>
                 <div className="ml-auto flex flex-col items-end">
                     <span className="flex items-center text-sm font-semibold text-green-400 bg-green-400/10 px-4 py-1 rounded-full border border-green-400/20">
                         <CheckCircle className="w-4 h-4 mr-2" /> Analysis Live
                     </span>
                     <p className="text-xs text-slate-500 mt-1">{file?.name}</p>
                 </div>
             </div>

             <div className="grid grid-cols-1 md:grid-cols-2 gap-8">
                 <div className="space-y-6">
                     <div>
                         <div className="flex items-center space-x-2 mb-4 text-[#00D4FF]">
                             <Target className="w-5 h-5" />
                             <h5 className="font-bold text-white uppercase tracking-tight">Core Competencies</h5>
                         </div>
                         <div className="flex flex-wrap gap-2">
                             {analysis.topSkills?.map(skill => (
                                 <span key={skill} className="bg-white/5 hover:bg-white/10 text-slate-200 text-sm px-4 py-1.5 rounded-xl border border-white/10 transition-colors">
                                     {skill}
                                 </span>
                             ))}
                         </div>
                     </div>

                     <div>
                         <div className="flex items-center space-x-2 mb-4 text-rose-400">
                             <AlertCircle className="w-5 h-5" />
                             <h5 className="font-bold text-white uppercase tracking-tight">Missing Keywords & Gaps</h5>
                         </div>
                         <div className="flex flex-wrap gap-2">
                             {analysis.missingSkills?.map(skill => (
                                 <span key={skill} className="bg-rose-500/10 text-rose-200 text-sm px-4 py-1.5 rounded-xl border border-rose-500/20">
                                     {skill}
                                 </span>
                             ))}
                         </div>
                     </div>
                 </div>

                 <div className="space-y-6 bg-white/5 p-6 rounded-3xl border border-white/5">
                     <div className="flex items-center space-x-2 mb-4 text-amber-400">
                         <Rocket className="w-5 h-5" />
                         <h5 className="font-bold text-white uppercase tracking-tight">Recruiter Recommendations</h5>
                     </div>
                     <ul className="space-y-4">
                         {analysis.suggestions?.map((suggestion, idx) => (
                            <li key={idx} className="flex items-start text-slate-300 text-sm leading-relaxed">
                                <span className="text-[#00D4FF] mr-3 font-bold">•</span>
                                {suggestion}
                            </li>
                         ))}
                     </ul>
                 </div>
             </div>

             <div className="mt-10 flex justify-center">
                 <button 
                    onClick={() => navigate('/interview')}
                    className="group relative inline-flex items-center justify-center px-10 py-4 font-bold text-white transition-all duration-200 bg-transparent border-2 border-[#00D4FF] rounded-full hover:bg-[#00D4FF] hover:text-slate-950 neon-glow"
                 >
                    Start AI Mock Interview
                    <Play className="w-5 h-5 ml-2 fill-current" />
                 </button>
             </div>
          </div>
          )}
      </div>
    </div>
  );
}
