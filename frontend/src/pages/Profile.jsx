import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';

const EXPERIENCE_LEVELS = [
  'Fresher',
  'Junior (1-2 yrs)',
  'Mid-Level (3-5 yrs)',
  'Senior (6-9 yrs)',
  'Lead / Architect (10+ yrs)',
];
const FOCUS_AREAS = [
  'Data Structures & Algorithms',
  'System Design',
  'Full Stack Development',
  'Machine Learning / AI',
  'DevOps & Cloud',
  'HR & Behavioral',
  'General Technical',
];

export default function Profile({ auth, setAuth }) {
  const navigate = useNavigate();

  // Derive a stable user identifier — prefer numeric id, fall back to email
  const userId  = auth?.id   || null;
  const userEmail = auth?.email || null;

  const [form, setForm] = useState({
    name:            auth?.name  || '',
    email:           auth?.email || '',
    title:           '',
    bio:             '',
    skills:          '',
    experienceLevel: '',
    targetRole:      '',
    githubUrl:       '',
    linkedinUrl:     '',
  });

  const [focusAreas, setFocusAreas] = useState([]);
  const [saving,  setSaving]  = useState(false);
  const [saved,   setSaved]   = useState(false);
  const [loading, setLoading] = useState(true);
  const [error,   setError]   = useState('');
  const [activeTab, setActiveTab] = useState('personal');

  // ── Load profile from backend ──────────────────────────────────────────
  useEffect(() => {
    if (!userEmail) { setLoading(false); return; }

    const url = userId
      ? `/api/user/profile/${userId}`
      : `/api/user/profile/email/${encodeURIComponent(userEmail)}`;

    axios.get(url)
      .then(res => {
        const u = res.data;
        setForm({
          name:            u.name            || auth?.name  || '',
          email:           u.email           || auth?.email || '',
          title:           u.title           || '',
          bio:             u.bio             || '',
          skills:          u.skills          || '',
          experienceLevel: u.experienceLevel || '',
          targetRole:      u.targetRole      || '',
          githubUrl:       u.githubUrl       || '',
          linkedinUrl:     u.linkedinUrl     || '',
        });
        // Merge the full user object (including id) back into auth
        const merged = { ...auth, ...u };
        localStorage.setItem('user', JSON.stringify(merged));
        setAuth(merged);
      })
      .catch(err => {
        // 404 just means a fresh profile — not an error worth showing
        if (err.response?.status !== 404) {
          setError('Could not load profile. Your changes will still be saved.');
        }
      })
      .finally(() => setLoading(false));
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // ── Helpers ────────────────────────────────────────────────────────────
  const handleChange = (field, value) => setForm(prev => ({ ...prev, [field]: value }));

  const toggleFocus = (area) =>
    setFocusAreas(prev => prev.includes(area) ? prev.filter(a => a !== area) : [...prev, area]);

  // ── Save ───────────────────────────────────────────────────────────────
  const handleSave = async (e) => {
    e.preventDefault();
    setError('');
    setSaving(true);
    setSaved(false);

    try {
      // Use numeric id if available, otherwise fall back to email endpoint
      const resolvedId = auth?.id || null;
      const url = resolvedId
        ? `/api/user/profile/${resolvedId}`
        : `/api/user/profile/email/${encodeURIComponent(userEmail)}`;

      const payload = { ...form, focusAreas: focusAreas.join(',') };
      const res = await axios.put(url, payload);
      const updated = res.data;

      const newAuth = { ...auth, ...updated };
      localStorage.setItem('user', JSON.stringify(newAuth));
      setAuth(newAuth);

      setSaved(true);
      setTimeout(() => setSaved(false), 3500);
    } catch (err) {
      const msg = err.response?.status === 404
        ? 'User not found. Please log out and sign up again.'
        : `Failed to save profile (${err.response?.status || 'network error'}). Check that the backend is running.`;
      setError(msg);
    } finally {
      setSaving(false);
    }
  };

  // ── Loading state ──────────────────────────────────────────────────────
  if (loading) {
    return (
      <div style={s.loadingPage}>
        <div style={s.spinner} />
        <p style={{ color: '#94a3b8', marginTop: 16 }}>Loading your profile…</p>
      </div>
    );
  }

  const initials = form.name
    ? form.name.split(' ').map(w => w[0]).join('').toUpperCase().slice(0, 2)
    : '?';

  const skillsList = form.skills
    ? form.skills.split(',').map(sk => sk.trim()).filter(Boolean)
    : [];

  // ── Render ─────────────────────────────────────────────────────────────
  return (
    <div style={s.page}>

      {/* ── Hero ── */}
      <div style={s.hero}>
        <div style={s.heroGlow} />
        <div style={s.heroContent}>
          <div style={s.avatar}>{initials}</div>
          <div>
            <h1 style={s.heroName}>{form.name || 'Your Name'}</h1>
            <p style={s.heroTitle}>{form.title || 'Add a professional title…'}</p>
            <p style={s.heroEmail}>{form.email}</p>
          </div>
          {saved && <div style={s.savedBadge}>✅ Profile Saved!</div>}
        </div>

        {/* Error banner */}
        {error && (
          <div style={s.errorBanner}>
            ⚠️ {error}
          </div>
        )}

        {/* Tabs */}
        <div style={s.tabs}>
          {[
            { id: 'personal',  label: '👤 Personal'  },
            { id: 'career',    label: '💼 Career'    },
            { id: 'skills',    label: '🛠 Skills'    },
            { id: 'interview', label: '🎯 Interview Prefs' },
          ].map(tab => (
            <button
              key={tab.id}
              style={activeTab === tab.id ? { ...s.tab, ...s.tabActive } : s.tab}
              onClick={() => setActiveTab(tab.id)}
              type="button"
            >
              {tab.label}
            </button>
          ))}
        </div>
      </div>

      {/* ── Form ── */}
      <form onSubmit={handleSave} style={s.formWrap}>

        {/* Personal Tab */}
        {activeTab === 'personal' && (
          <div style={s.section}>
            <h2 style={s.sectionTitle}>Personal Information</h2>
            <p style={s.sectionSub}>How the AI interviewer will greet and address you.</p>

            <div style={s.grid2}>
              <Field label="Full Name"          value={form.name}       onChange={v => handleChange('name', v)}       placeholder="Jane Doe" />
              <Field label="Professional Title" value={form.title}      onChange={v => handleChange('title', v)}      placeholder="Software Engineer" />
            </div>
            <Field
              label="Professional Bio"
              value={form.bio}
              onChange={v => handleChange('bio', v)}
              placeholder="Brief summary of who you are, what you've built, and what excites you…"
              multiline rows={4}
            />
            <div style={s.grid2}>
              <Field label="LinkedIn URL" value={form.linkedinUrl} onChange={v => handleChange('linkedinUrl', v)} placeholder="https://linkedin.com/in/janedoe" />
              <Field label="GitHub URL"   value={form.githubUrl}   onChange={v => handleChange('githubUrl', v)}   placeholder="https://github.com/janedoe" />
            </div>
          </div>
        )}

        {/* Career Tab */}
        {activeTab === 'career' && (
          <div style={s.section}>
            <h2 style={s.sectionTitle}>Career Details</h2>
            <p style={s.sectionSub}>Calibrate interview difficulty and context.</p>

            <div style={s.fieldGroup}>
              <label style={s.label}>Target Role</label>
              <input
                style={s.input}
                value={form.targetRole}
                onChange={e => handleChange('targetRole', e.target.value)}
                placeholder="e.g. Senior Software Engineer, Data Scientist, ML Engineer…"
              />
            </div>

            <div style={s.fieldGroup}>
              <label style={s.label}>Experience Level</label>
              <div style={s.chipGroup}>
                {EXPERIENCE_LEVELS.map(level => (
                  <button
                    key={level} type="button"
                    style={form.experienceLevel === level ? { ...s.chip, ...s.chipActive } : s.chip}
                    onClick={() => handleChange('experienceLevel', level)}
                  >
                    {level}
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}

        {/* Skills Tab */}
        {activeTab === 'skills' && (
          <div style={s.section}>
            <h2 style={s.sectionTitle}>Technical Skills</h2>
            <p style={s.sectionSub}>The AI will probe these skills using your resume during the interview.</p>

            <div style={s.fieldGroup}>
              <label style={s.label}>Skills <span style={{ color:'#64748b', textTransform:'none', fontWeight:400 }}>(comma-separated)</span></label>
              <textarea
                style={{ ...s.input, minHeight: '80px', resize: 'vertical' }}
                value={form.skills}
                onChange={e => handleChange('skills', e.target.value)}
                placeholder="Java, Spring Boot, React, PostgreSQL, Docker, Python, Machine Learning…"
              />
            </div>

            {skillsList.length > 0 && (
              <div style={s.fieldGroup}>
                <label style={s.label}>Preview</label>
                <div style={s.skillPreview}>
                  {skillsList.map((sk, i) => (
                    <span key={i} style={s.skillTag}>{sk}</span>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}

        {/* Interview Preferences Tab */}
        {activeTab === 'interview' && (
          <div style={s.section}>
            <h2 style={s.sectionTitle}>Interview Preferences</h2>
            <p style={s.sectionSub}>The AI will weight its questions towards these areas.</p>

            <div style={s.fieldGroup}>
              <label style={s.label}>Focus Areas <span style={{ color:'#64748b', textTransform:'none', fontWeight:400 }}>(select all that apply)</span></label>
              <div style={s.chipGroup}>
                {FOCUS_AREAS.map(area => (
                  <button
                    key={area} type="button"
                    style={focusAreas.includes(area) ? { ...s.chip, ...s.chipActive } : s.chip}
                    onClick={() => toggleFocus(area)}
                  >
                    {focusAreas.includes(area) ? '✓ ' : ''}{area}
                  </button>
                ))}
              </div>
            </div>

            <div style={s.infoBox}>
              <p style={s.infoTitle}>💡 How your profile powers the AI</p>
              <ul style={s.infoList}>
                <li>Questions calibrated to your <strong>experience level</strong></li>
                <li>Probes <strong>skills</strong> from your profile + resume (RAG)</li>
                <li>Focused on your chosen <strong>interview areas</strong></li>
                <li>Addresses you by <strong>name and role</strong> like a real recruiter</li>
              </ul>
            </div>
          </div>
        )}

        {/* Save Bar */}
        <div style={s.saveBar}>
          <button type="button" style={s.secondaryBtn} onClick={() => navigate('/')}>
            ← Dashboard
          </button>
          <button
            id="profile-save-btn"
            type="submit"
            disabled={saving}
            style={saving ? { ...s.saveBtn, opacity: 0.6, cursor: 'not-allowed' } : s.saveBtn}
          >
            {saving ? 'Saving…' : '💾 Save Profile'}
          </button>
        </div>
      </form>
    </div>
  );
}

/* ── Field helper ── */
function Field({ label, value, onChange, placeholder, multiline, rows }) {
  const inputStyle = {
    background: 'rgba(255,255,255,0.05)',
    border: '1px solid rgba(255,255,255,0.12)',
    borderRadius: '12px',
    padding: '14px 16px',
    fontSize: '14px',
    color: '#f1f5f9',
    width: '100%',
    outline: 'none',
    resize: multiline ? 'vertical' : undefined,
    minHeight: multiline ? `${(rows || 3) * 28}px` : undefined,
    boxSizing: 'border-box',
    fontFamily: 'inherit',
  };
  return (
    <div style={s.fieldGroup}>
      <label style={s.label}>{label}</label>
      {multiline
        ? <textarea style={inputStyle} value={value} onChange={e => onChange(e.target.value)} placeholder={placeholder} rows={rows || 3} />
        : <input    style={inputStyle} value={value} onChange={e => onChange(e.target.value)} placeholder={placeholder} />
      }
    </div>
  );
}

/* ── Styles ── */
const s = {
  page: {
    minHeight: '100vh',
    background: 'linear-gradient(160deg, #0d1117 0%, #161b27 50%, #0d1117 100%)',
    fontFamily: "'Inter', 'Segoe UI', sans-serif",
    color: '#f1f5f9',
  },
  loadingPage: {
    minHeight: '100vh',
    display: 'flex', flexDirection: 'column',
    alignItems: 'center', justifyContent: 'center',
    background: '#0d1117',
  },
  spinner: {
    width: 40, height: 40,
    border: '3px solid rgba(124,58,237,0.3)',
    borderTop: '3px solid #7c3aed',
    borderRadius: '50%',
    animation: 'spin 1s linear infinite',
  },
  hero: {
    position: 'relative',
    background: 'linear-gradient(135deg, rgba(124,58,237,0.18), rgba(79,70,229,0.12))',
    borderBottom: '1px solid rgba(255,255,255,0.08)',
    padding: '40px 40px 0 40px',
    overflow: 'hidden',
  },
  heroGlow: {
    position: 'absolute', top: -80, left: -80,
    width: 300, height: 300,
    background: 'radial-gradient(circle, rgba(124,58,237,0.3) 0%, transparent 70%)',
    pointerEvents: 'none',
  },
  heroContent: {
    display: 'flex', alignItems: 'center', gap: 24,
    marginBottom: 24, flexWrap: 'wrap', position: 'relative',
  },
  avatar: {
    width: 72, height: 72, borderRadius: '50%',
    background: 'linear-gradient(135deg, #7c3aed, #4f46e5)',
    display: 'flex', alignItems: 'center', justifyContent: 'center',
    fontSize: 26, fontWeight: 800, color: '#fff', flexShrink: 0,
    boxShadow: '0 0 0 4px rgba(124,58,237,0.3)',
  },
  heroName:  { fontSize: 26, fontWeight: 800, margin: '0 0 4px 0', color: '#f1f5f9' },
  heroTitle: { fontSize: 15, color: '#a78bfa', margin: '0 0 4px 0' },
  heroEmail: { fontSize: 13, color: '#64748b', margin: 0 },
  savedBadge: {
    marginLeft: 'auto',
    background: 'rgba(34,197,94,0.15)',
    border: '1px solid rgba(34,197,94,0.4)',
    color: '#4ade80', borderRadius: 12,
    padding: '8px 16px', fontSize: 14, fontWeight: 600,
  },
  errorBanner: {
    background: 'rgba(239,68,68,0.12)',
    border: '1px solid rgba(239,68,68,0.35)',
    color: '#f87171', borderRadius: 12,
    padding: '12px 20px', fontSize: 14, marginBottom: 16,
  },
  tabs: { display: 'flex', gap: 4 },
  tab: {
    background: 'none', border: 'none',
    borderBottom: '3px solid transparent',
    color: '#64748b', fontSize: 14, fontWeight: 600,
    padding: '12px 20px', cursor: 'pointer',
  },
  tabActive: { color: '#a78bfa', borderBottom: '3px solid #7c3aed' },
  formWrap: { maxWidth: 860, margin: '0 auto', padding: '40px 40px 80px' },
  section: { display: 'flex', flexDirection: 'column', gap: 24 },
  sectionTitle: { fontSize: 22, fontWeight: 700, color: '#f1f5f9', margin: 0 },
  sectionSub: { fontSize: 14, color: '#64748b', margin: '-16px 0 0 0' },
  grid2: { display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))', gap: 20 },
  fieldGroup: { display: 'flex', flexDirection: 'column', gap: 8 },
  label: { fontSize: 12, fontWeight: 700, color: '#94a3b8', letterSpacing: '0.8px', textTransform: 'uppercase' },
  input: {
    background: 'rgba(255,255,255,0.05)',
    border: '1px solid rgba(255,255,255,0.12)',
    borderRadius: '12px', padding: '14px 16px',
    fontSize: '14px', color: '#f1f5f9', outline: 'none',
    fontFamily: 'inherit',
  },
  chipGroup: { display: 'flex', flexWrap: 'wrap', gap: 10 },
  chip: {
    background: 'rgba(255,255,255,0.05)',
    border: '1px solid rgba(255,255,255,0.12)',
    borderRadius: '20px', padding: '8px 18px',
    fontSize: 13, color: '#94a3b8', cursor: 'pointer',
  },
  chipActive: {
    background: 'rgba(124,58,237,0.25)',
    border: '1px solid #7c3aed', color: '#c4b5fd', fontWeight: 600,
  },
  skillPreview: { display: 'flex', flexWrap: 'wrap', gap: 8 },
  skillTag: {
    background: 'linear-gradient(135deg, rgba(79,70,229,0.3), rgba(124,58,237,0.2))',
    border: '1px solid rgba(124,58,237,0.4)',
    color: '#c4b5fd', borderRadius: '8px',
    padding: '5px 12px', fontSize: 13, fontWeight: 500,
  },
  infoBox: {
    background: 'rgba(124,58,237,0.1)',
    border: '1px solid rgba(124,58,237,0.3)',
    borderRadius: 16, padding: 24,
  },
  infoTitle: { fontSize: 15, fontWeight: 700, color: '#c4b5fd', margin: '0 0 12px 0' },
  infoList: {
    margin: 0, paddingLeft: 20,
    display: 'flex', flexDirection: 'column', gap: 8,
    color: '#94a3b8', fontSize: 14,
  },
  saveBar: {
    display: 'flex', justifyContent: 'space-between', alignItems: 'center',
    marginTop: 40, paddingTop: 24,
    borderTop: '1px solid rgba(255,255,255,0.08)',
    flexWrap: 'wrap', gap: 16,
  },
  secondaryBtn: {
    background: 'rgba(255,255,255,0.06)',
    border: '1px solid rgba(255,255,255,0.12)',
    color: '#94a3b8', borderRadius: 12,
    padding: '12px 24px', fontSize: 14, fontWeight: 600, cursor: 'pointer',
  },
  saveBtn: {
    background: 'linear-gradient(135deg, #7c3aed, #4f46e5)',
    color: '#fff', border: 'none', borderRadius: 14,
    padding: '14px 36px', fontSize: 16, fontWeight: 700, cursor: 'pointer',
    boxShadow: '0 4px 20px rgba(124,58,237,0.45)',
  },
};
