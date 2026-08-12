import { useNavigate } from 'react-router-dom';
import { Bookmark } from 'lucide-react';

export default function RoadmapGenerator() {
  const navigate = useNavigate();

  const roleBased = [
    'Frontend', 'Backend', 'Full Stack', 'DevOps', 'DevSecOps', 'Data Analyst',
    'AI Engineer', 'AI and Data Scientist', 'Data Engineer', 'Android', 'Machine Learning',
    'PostgreSQL', 'iOS', 'Blockchain', 'QA', 'Software Architect', 'Cyber Security',
    'UX Design', 'Technical Writer', 'Game Developer', 'Server Side Game Developer',
    'MLOps', 'Product Manager', 'Engineering Manager', 'Developer Relations', 'BI Analyst'
  ];

  const skillBased = [
    'SQL', 'Computer Science', 'React', 'Vue', 'Angular', 'JavaScript',
    'TypeScript', 'Node.js', 'Python', 'System Design', 'Java', 'ASP.NET Core',
    'API Design', 'Spring Boot', 'Flutter', 'C++', 'Rust', 'Go Roadmap',
    'Design and Architecture', 'GraphQL', 'React Native'
  ];

  const goToRoadmap = (selectedSkill) => {
    navigate(`/roadmap/${encodeURIComponent(selectedSkill)}`);
  };

  const RoadmapGrid = ({ items }) => (
    <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
      {items.map(s => (
        <button
          key={s}
          onClick={() => goToRoadmap(s)}
          className="bg-slate-900 border border-slate-800 hover:border-blue-500 hover:bg-slate-800 text-slate-300 flex justify-between items-center px-4 py-4 rounded-lg transition-all text-left"
        >
          <span className="text-sm font-medium">{s}</span>
          <Bookmark className="w-4 h-4 text-slate-600 hover:text-slate-400" />
        </button>
      ))}
    </div>
  );

  return (
    <div className="bg-[#0B1120] p-8 min-h-[calc(100vh-140px)]">
      <div className="max-w-6xl mx-auto space-y-12">
        <div>
          <h2 className="text-xl font-bold text-white mb-6">Role-based Roadmaps</h2>
          <RoadmapGrid items={roleBased} />
        </div>

        <div className="relative flex py-5 items-center">
          <div className="flex-grow border-t border-slate-800"></div>
          <span className="flex-shrink-0 mx-4 text-slate-400 bg-slate-900 px-4 py-1 rounded-full text-sm">Skill-based Roadmaps</span>
          <div className="flex-grow border-t border-slate-800"></div>
        </div>

        <div>
          <RoadmapGrid items={skillBased} />
        </div>
      </div>
    </div>
  );
}
