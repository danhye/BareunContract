import { create } from "zustand";

interface AnalysisResult {
  riskScore: number;
  criticalIssues: string[];
  safeClauses: string[];
  summary: string;
}

interface ChatMessage {
  id: string;
  role: "user" | "assistant";
  content: string;
  timestamp: Date;
  isAudio?: boolean;
  clauseId?: number; // Index of the clause discussed
}

interface AppState {
  file: File | null;
  setFile: (file: File | null) => void;

  isAnalyzing: boolean;
  setIsAnalyzing: (isAnalyzing: boolean) => void;

  analysisResult: AnalysisResult | null;
  setAnalysisResult: (result: AnalysisResult | null) => void;

  chatMessages: ChatMessage[];
  addChatMessage: (message: ChatMessage) => void;

  contractId: string | null;
  setContractId: (id: string | null) => void;

  accessToken: string | null;
  setAccessToken: (token: string | null) => void;

  currentView: "home" | "analyzing" | "result" | "chat";
  setCurrentView: (view: "home" | "analyzing" | "result" | "chat") => void;

  hasTypedSummary: boolean;
  setHasTypedSummary: (typed: boolean) => void;
}

export const useStore = create<AppState>((set) => ({
  file: null,
  setFile: (file) => set({ file, hasTypedSummary: false }),

  isAnalyzing: false,
  setIsAnalyzing: (isAnalyzing) => set({ isAnalyzing }),

  analysisResult: null,
  setAnalysisResult: (result) => set({ analysisResult: result }),

  chatMessages: [],
  addChatMessage: (message) =>
    set((state) => ({ chatMessages: [...state.chatMessages, message] })),

  contractId: null,
  setContractId: (contractId) => set({ contractId }),

  accessToken: null,
  setAccessToken: (accessToken) => set({ accessToken }),

  currentView: "home",
  setCurrentView: (view) => set({ currentView: view }),

  hasTypedSummary: false,
  setHasTypedSummary: (hasTypedSummary) => set({ hasTypedSummary }),
}));
