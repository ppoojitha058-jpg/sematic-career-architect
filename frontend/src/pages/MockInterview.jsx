import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import { Mic, PhoneOff, Volume2, ShieldCheck, MessageSquare } from 'lucide-react';

export default function MockInterview() {
  const [messages, setMessages] = useState([]);
  const [status, setStatus] = useState('STANDBY');
  const [isListening, setIsListening] = useState(false);
  const [isSpeaking, setIsSpeaking] = useState(false);
  const [interviewActive, setInterviewActive] = useState(false);
  const [resumeReady, setResumeReady] = useState(false);
  
  const socketRef = useRef(null);
  const recognitionRef = useRef(null);
  const speechTimeoutRef = useRef(null);
  const transcriptBufferRef = useRef('');
  const isSpeakingRef = useRef(false);
  const navigate = useNavigate();

  useEffect(() => {
    // Check resume status
    axios.get('/api/resume/latest').then(res => {
        setResumeReady(res.data.exists);
    });

    // Initialize Speech Recognition
    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (SpeechRecognition) {
      const recognition = new SpeechRecognition();
      recognition.continuous = true;
      recognition.interimResults = true;
      recognition.lang = 'en-US';

      recognition.onresult = (event) => {
        // BARGE-IN: If user starts speaking, stop AI speech immediately
        if (isSpeakingRef.current) {
          window.speechSynthesis.cancel();
          isSpeakingRef.current = false;
          setIsSpeaking(false);
          setStatus('LISTENING...');
        }

        for (let i = event.resultIndex; i < event.results.length; ++i) {
          const transcript = event.results[i][0].transcript;
          
          if (event.results[i].isFinal && transcript.trim()) {
             transcriptBufferRef.current += (transcriptBufferRef.current ? ' ' : '') + transcript.trim();
             
             if (speechTimeoutRef.current) clearTimeout(speechTimeoutRef.current);
             
             speechTimeoutRef.current = setTimeout(() => {
                 if (transcriptBufferRef.current) {
                     sendMessage(transcriptBufferRef.current);
                     transcriptBufferRef.current = '';
                 }
             }, 3000);
          }
        }
      };

      recognition.onend = () => {
          if (!isSpeakingRef.current) {
              try { recognition.start(); } catch(e) {} 
          }
      };
      recognition.onerror = (event) => {
          setStatus(`Mic Error: ${event.error}. Please check permissions.`);
          setIsListening(false);
      };
      recognitionRef.current = recognition;
    }

    return () => {
      if (socketRef.current) socketRef.current.close();
      if (recognitionRef.current) recognitionRef.current.stop();
      if (speechTimeoutRef.current) clearTimeout(speechTimeoutRef.current);
    };
  }, []); // Run only once on mount

  const connectWebSocket = () => {
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const socket = new WebSocket(`${protocol}//${window.location.host}/ws-interview`);

    socket.onopen = () => {
      setStatus('CONNECTED');
      socket.send(JSON.stringify({ type: 'START' }));
    };

    socket.onmessage = (event) => {
      const response = JSON.parse(event.data);
      handleAIResponse(response.aiReply);
    };

    socket.onclose = () => {
      setStatus('DISCONNECTED');
      setInterviewActive(false);
    };

    socketRef.current = socket;
  };

  const startInterview = () => {
    setInterviewActive(true);
    setMessages([]);
    connectWebSocket();
  };

  const stopInterview = () => {
    if (socketRef.current) socketRef.current.close();
    setInterviewActive(false);
    setStatus('STANDBY');
  };

  const handleAIResponse = async (text) => {
    setMessages(prev => [...prev, { role: 'ai', content: text }]);
    await speakText(text);
  };

  const speakText = (text) => {
    return new Promise((resolve) => {
      setIsSpeaking(true);
      isSpeakingRef.current = true;
      setStatus('AI SPEAKING');
      
      // We no longer stop recognition here to allow "Barge-in"
      
      const utterance = new SpeechSynthesisUtterance(text);
      const voices = window.speechSynthesis.getVoices();
      const preferredVoice = voices.find(v => 
        (v.name.includes('Google') || v.name.includes('Natural')) && v.lang.startsWith('en')
      ) || voices.find(v => v.lang.startsWith('en'));
      
      if (preferredVoice) utterance.voice = preferredVoice;
      utterance.rate = 0.9;

      utterance.onstart = () => {
        // Start listening as soon as AI starts speaking
        startListening();
      };

      utterance.onend = () => {
        setIsSpeaking(false);
        isSpeakingRef.current = false;
        setStatus('LISTENING');
        resolve();
      };
      
      utterance.onerror = () => {
        setIsSpeaking(false);
        isSpeakingRef.current = false;
        startListening();
        resolve();
      };

      window.speechSynthesis.speak(utterance);
    });
  };

  const startListening = () => {
    if (recognitionRef.current) {
      setIsListening(true);
      try { 
        recognitionRef.current.start(); 
      } catch(e) {
        // Recognition might already be started, which is fine
      }
    }
  };

  const sendMessage = (text) => {
    // BARGE-IN LOGIC: If AI is speaking and user starts talking, stop the AI
    if (isSpeakingRef.current) {
      window.speechSynthesis.cancel();
      setIsSpeaking(false);
      isSpeakingRef.current = false;
    }

    setMessages(prev => [...prev, { role: 'user', content: text }]);
    if (socketRef.current && socketRef.current.readyState === WebSocket.OPEN) {
      socketRef.current.send(JSON.stringify({ type: 'MESSAGE', content: text }));
      setStatus('THINKING');
    }
  };

  return (
    <div className="min-h-[calc(100vh-140px)] flex flex-col lg:flex-row gap-8 p-4">
      
      {/* Left: Interview Visualizer */}
      <div className="flex-1 glass-card flex flex-col items-center justify-center relative overflow-hidden p-12">
        <div className={`absolute inset-0 bg-gradient-to-b from-[#00D4FF]/5 to-transparent transition-opacity duration-1000 ${interviewActive ? 'opacity-100' : 'opacity-0'}`} />
        
        <div className="relative z-10 text-center space-y-8">
            <div className={`w-48 h-48 rounded-full border-4 flex items-center justify-center transition-all duration-500 ${
                isListening ? 'pulse-neon' : isSpeaking ? 'border-[#00D4FF] shadow-[0_0_20px_#00D4FF]' : 'border-white/10'
            }`}>
                {isListening ? (
                    <Mic className="w-20 h-20 text-[#00D4FF] animate-bounce" />
                ) : isSpeaking ? (
                    <Volume2 className="w-20 h-20 text-[#00D4FF]" />
                ) : (
                    <ShieldCheck className="w-20 h-20 text-white/20" />
                )}
            </div>

            <div className="space-y-2">
                <h2 className="text-3xl font-bold text-white tracking-tight">
                    {interviewActive ? (isSpeaking ? 'AI Interviewer' : isListening ? 'Speak Now' : 'Processing...') : 'System Standby'}
                </h2>
                <p className="neon-text font-medium uppercase tracking-widest text-sm">{status}</p>
            </div>

            <div className="flex gap-4">
                {!interviewActive ? (
                    <button 
                        onClick={startInterview}
                        disabled={!resumeReady}
                        className="px-8 py-3 rounded-full bg-[#00D4FF] text-slate-950 font-bold hover:shadow-[0_0_25px_#00D4FF] transition-all disabled:opacity-50"
                    >
                        Begin Session
                    </button>
                ) : (
                    <button 
                        onClick={stopInterview}
                        className="px-8 py-3 rounded-full border-2 border-rose-500 text-rose-500 font-bold hover:bg-rose-500 hover:text-white transition-all"
                    >
                        End Call
                    </button>
                )}
            </div>
        </div>
      </div>

      {/* Right: Transcript & Context */}
      <div className="w-full lg:w-[400px] flex flex-col gap-6">
        <div className="glass-card flex-1 flex flex-col overflow-hidden">
            <div className="p-6 border-b border-white/10 flex items-center justify-between">
                <h3 className="font-bold flex items-center gap-2">
                    <MessageSquare className="w-4 h-4 text-[#00D4FF]" />
                    Live Transcript
                </h3>
            </div>
            <div className="flex-1 overflow-y-auto p-6 space-y-6">
                {messages.length === 0 && (
                    <p className="text-slate-500 text-sm italic">The interview conversation will appear here in real-time.</p>
                )}
                {messages.map((msg, i) => (
                    <div key={i} className={`flex flex-col ${msg.role === 'user' ? 'items-end' : 'items-start'}`}>
                        <span className="text-[10px] uppercase tracking-widest text-slate-500 mb-1">{msg.role === 'ai' ? 'Interviewer' : 'You'}</span>
                        <div className={`max-w-[90%] p-4 rounded-2xl text-sm ${
                            msg.role === 'user' ? 'bg-[#00D4FF]/10 text-white border border-[#00D4FF]/20' : 'bg-white/5 text-slate-300'
                        }`}>
                            {msg.content}
                        </div>
                    </div>
                ))}
            </div>
        </div>

        <div className="glass-card p-6 space-y-4">
            <h4 className="text-xs font-bold uppercase tracking-widest text-slate-500">Session Guidelines</h4>
            <ul className="space-y-3 text-xs text-slate-400">
                <li className="flex gap-2">
                    <span className="text-[#00D4FF]">01</span>
                    Speak clearly and wait for the pulse to end before answering.
                </li>
                <li className="flex gap-2">
                    <span className="text-[#00D4FF]">02</span>
                    The AI will ask one question at a time based on your specific resume gaps.
                </li>
            </ul>
        </div>
      </div>
    </div>
  );
}
