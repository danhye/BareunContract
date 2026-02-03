import { create } from "zustand";
import { persist } from "zustand/middleware";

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

  pollingCount: number;
  setPollingCount: (count: number | ((prev: number) => number)) => void;

  isHydrated: boolean;
  setIsHydrated: (isHydrated: boolean) => void;

  resetAnalysisData: () => void;
}

export const useStore = create<AppState>()(
  persist(
    (set) => ({
      file: null,
      setFile: (file) =>
        set({
          file,
          hasTypedSummary: false,
          contractId: null,
          accessToken: null,
          pollingCount: 0,
        }),

      isAnalyzing: false,
      setIsAnalyzing: (isAnalyzing) => set({ isAnalyzing }),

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

      pollingCount: 0,
      setPollingCount: (count) =>
        set((state) => ({
          pollingCount: typeof count === "function" ? count(state.pollingCount) : count,
        })),

      isHydrated: false,
      setIsHydrated: (isHydrated) => set({ isHydrated }),

      resetAnalysisData: () =>
        set({
          file: null,
          contractId: null,
          accessToken: null,
          isAnalyzing: false,
          hasTypedSummary: false,
          chatMessages: [],
          pollingCount: 0,
        }),
    }),
    {
      name: "analysis-storage",
      onRehydrateStorage: () => (state) => {
        state?.setIsHydrated(true);
      },
      partialize: (state) => ({
        contractId: state.contractId,
        accessToken: state.accessToken,
        isAnalyzing: state.isAnalyzing,
        pollingCount: state.pollingCount,
      }),
    },
  ),
);
