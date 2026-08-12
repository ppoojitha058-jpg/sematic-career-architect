import { NavLink } from 'react-router-dom';
import { LayoutDashboard, FileText, Bot, Map, Target, Briefcase, Bookmark, User, Settings, LogOut } from 'lucide-react';

export default function Sidebar() {
  const navItems = [
    { name: 'Dashboard', icon: LayoutDashboard, path: '/' },
    { name: 'Resume Analyzer', icon: FileText, path: '/resume' },
    { name: 'AI Mock Interview', icon: Bot, path: '/interview', badge: 'LIVE' },
    { name: 'Skill Gap Detector', icon: Target, path: '/skill-gap' },
    { name: 'Roadmap Generator', icon: Map, path: '/roadmap' },
  ];

  const secondaryItems = [
    { name: 'Job Recommender', icon: Briefcase, path: '/jobs' },
    { name: 'Saved Jobs', icon: Bookmark, path: '/saved' },
    { name: 'Profile', icon: User, path: '/profile' },
  ];

  return (
    <div className="w-64 h-screen bg-[#060D1A] border-r border-slate-800 flex flex-col fixed left-0 top-0 text-slate-300">
      <div className="p-6 flex items-center space-x-3">
        <div className="w-8 h-8 rounded-lg bg-blue-600 flex items-center justify-center">
          <Bot className="text-white w-5 h-5" />
        </div>
        <div>
          <h1 className="text-white font-bold text-lg">Career Architect</h1>
          <p className="text-xs text-slate-400">AI Career Companion</p>
        </div>
      </div>

      <div className="flex-1 overflow-y-auto px-4 py-2 space-y-6">
        <div>
          <p className="px-3 text-xs font-semibold text-slate-500 uppercase tracking-wider mb-2">Main</p>
          <div className="space-y-1">
            {navItems.map((item) => (
              <NavLink
                key={item.name}
                to={item.path}
                className={({ isActive }) =>
                  `flex items-center justify-between px-3 py-2.5 rounded-lg text-sm font-medium transition-colors ${
                    isActive ? 'bg-blue-600/10 text-blue-500' : 'hover:bg-slate-800/50 hover:text-slate-100'
                  }`
                }
              >
                <div className="flex items-center space-x-3">
                  <item.icon className="w-4 h-4" />
                  <span>{item.name}</span>
                </div>
                {item.badge && (
                  <span className="text-[10px] font-bold bg-blue-600 text-white px-2 py-0.5 rounded-full">
                    {item.badge}
                  </span>
                )}
              </NavLink>
            ))}
          </div>
        </div>

        <div>
          <div className="space-y-1">
            {secondaryItems.map((item) => (
              <NavLink
                key={item.name}
                to={item.path}
                className={({ isActive }) =>
                  `flex items-center space-x-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-colors ${
                    isActive ? 'bg-blue-600/10 text-blue-500' : 'hover:bg-slate-800/50 hover:text-slate-100'
                  }`
                }
              >
                <item.icon className="w-4 h-4" />
                <span>{item.name}</span>
              </NavLink>
            ))}
          </div>
        </div>
      </div>
      
      <div className="p-4 border-t border-slate-800 space-y-2">
        <button className="flex w-full items-center space-x-3 px-3 py-2.5 rounded-lg text-sm font-medium hover:bg-slate-800/50 transition-colors">
            <Settings className="w-4 h-4" />
            <span>Settings</span>
        </button>
        <button className="flex w-full items-center space-x-3 px-3 py-2.5 rounded-lg text-sm font-medium hover:bg-slate-800/50 transition-colors text-red-400 hover:text-red-300">
            <LogOut className="w-4 h-4" />
            <span>Logout</span>
        </button>
      </div>
    </div>
  );
}
