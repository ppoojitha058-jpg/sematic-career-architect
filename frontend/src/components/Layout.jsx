import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { UserCircle, LogOut } from 'lucide-react';
import Sidebar from './Sidebar';

export default function Layout({ auth, setAuth, children }) {
  const [showProfileMenu, setShowProfileMenu] = useState(false);
  const navigate = useNavigate();

  const initials = auth?.name 
    ? auth.name.split(' ').map(w => w[0]).join('').toUpperCase().slice(0, 2) 
    : '?';
  return (
    <div className="min-h-screen bg-[#0B1120] text-slate-200">
      <Sidebar />
      <div className="ml-64 p-8">
        {/* Top bar can be added here */}
        <div className="flex justify-between items-center mb-8">
           <div>
             <h2 className="text-2xl font-bold text-white">Welcome back, {auth?.name || 'User'} 👋</h2>
             <p className="text-sm text-slate-400">Ready for your next interview?</p>
           </div>
           <div className="flex items-center space-x-6 relative">
              <div className="flex items-center space-x-2 text-sm text-green-400 bg-green-400/10 px-3 py-1.5 rounded-full">
                 <div className="w-2 h-2 bg-green-400 rounded-full animate-pulse"></div>
                 <span>System Online</span>
              </div>
              
              {/* Profile Avatar Dropdown */}
              <div className="relative">
                <button 
                  onClick={() => setShowProfileMenu(!showProfileMenu)} 
                  className="w-10 h-10 rounded-full bg-gradient-to-tr from-[#00D4FF] to-[#0055FF] flex items-center justify-center text-slate-950 font-bold shadow-[0_0_15px_rgba(0,212,255,0.3)] hover:shadow-[0_0_25px_rgba(0,212,255,0.6)] transition-all"
                >
                  {initials}
                </button>

                {showProfileMenu && (
                  <>
                    <div className="fixed inset-0 z-40" onClick={() => setShowProfileMenu(false)}></div>
                    <div className="absolute right-0 mt-3 w-72 glass-card rounded-2xl border border-white/10 overflow-hidden z-50 animate-in slide-in-from-top-2 fade-in duration-200">
                      <div className="p-5 border-b border-white/10 bg-white/5">
                          <p className="font-bold text-white text-lg">{auth?.name || 'User'}</p>
                          <p className="text-xs text-slate-400">{auth?.email || 'No email provided'}</p>
                      </div>
                      <div className="p-4 space-y-3 text-sm">
                          <div className="flex justify-between items-center">
                            <span className="text-slate-400 text-xs uppercase tracking-widest">Target Role</span>
                            <span className="text-white font-medium">{auth?.targetRole || 'Not set'}</span>
                          </div>
                          <div className="flex justify-between items-center">
                            <span className="text-slate-400 text-xs uppercase tracking-widest">Experience</span>
                            <span className="text-white font-medium">{auth?.experienceLevel || 'Not set'}</span>
                          </div>
                          <div className="flex justify-between items-center">
                            <span className="text-slate-400 text-xs uppercase tracking-widest">Skills Added</span>
                            <span className="text-[#00D4FF] font-medium bg-[#00D4FF]/10 px-2 py-0.5 rounded">
                              {auth?.skills ? auth.skills.split(',').length : 0}
                            </span>
                          </div>
                      </div>
                      <div className="p-2 border-t border-white/10 bg-black/20">
                          <button 
                            onClick={() => { navigate('/profile'); setShowProfileMenu(false); }} 
                            className="w-full text-left px-4 py-2.5 rounded-lg text-slate-300 hover:bg-white/10 hover:text-white transition-colors text-sm flex items-center gap-3 font-medium"
                          >
                              <UserCircle size={18} className="text-[#00D4FF]" /> Edit Profile
                          </button>
                          <button 
                            onClick={() => { setAuth(null); navigate('/login'); }} 
                            className="w-full text-left px-4 py-2.5 rounded-lg text-rose-400 hover:bg-rose-500/10 transition-colors text-sm flex items-center gap-3 mt-1 font-medium"
                          >
                              <LogOut size={18} /> Sign Out
                          </button>
                      </div>
                    </div>
                  </>
                )}
              </div>
           </div>
        </div>
        <main>{children}</main>
      </div>
    </div>
  );
}
