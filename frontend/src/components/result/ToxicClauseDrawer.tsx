import { useState, useEffect } from "react";
import { motion, AnimatePresence } from "framer-motion";
import {
  ChevronRight,
  Quote,
  ShieldAlert,
  Lightbulb,
  FileText,
} from "lucide-react";
import { cn, formatAnalysisText } from "../../lib/utils";
import type { AnalysisResultItem } from "../../types/api";

interface ToxicClauseDrawerProps {
  isOpen: boolean;
  onClose: () => void;
  selectedPage: number | null;
  selectedClauses: AnalysisResultItem[];
}

const ToxicClauseDrawer = ({
  isOpen,
  onClose,
  selectedPage,
  selectedClauses,
}: ToxicClauseDrawerProps) => {
  const [activeTabIndex, setActiveTabIndex] = useState(0);

  // Reset tab index when page or visibility changes
  useEffect(() => {
    setActiveTabIndex(0);
  }, [selectedPage, isOpen]);

  const activeClause = selectedClauses[activeTabIndex];

  const renderAnalysisContent = (text: string) => {
    if (!text) return null;
    return formatAnalysisText(text)
      .split("\n")
      .map((line, i) => (
        <div key={i} className="min-h-[1.5em] whitespace-pre-wrap">
          {line}
        </div>
      ));
  };

  return (
    <AnimatePresence>
      {isOpen && (
        <>
          {/* Backdrop */}
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            onClick={onClose}
            className="absolute inset-0 bg-black/30 backdrop-blur-[2px] z-[100]"
          />

          {/* Drawer */}
          <motion.div
            initial={{ x: "-100%" }}
            animate={{ x: 0 }}
            exit={{ x: "-100%" }}
            transition={{ type: "spring", damping: 25, stiffness: 200 }}
            className="absolute left-0 top-0 bottom-0 w-[85%] max-w-md bg-white shadow-2xl z-[110] flex flex-col rounded-none"
          >
            {/* Header */}
            <div className="sticky top-0 bg-white border-b border-slate-200 px-6 py-4 flex items-center justify-between z-20">
              <div>
                <h3 className="text-lg font-black text-[#203b6d]">
                  {selectedPage}페이지 독소조항
                </h3>
                <p className="text-xs text-slate-400 font-bold mt-0.5">
                  총 {selectedClauses.length}건의 위험 요소
                </p>
              </div>
              <button
                onClick={onClose}
                className="p-2 hover:bg-slate-100 transition-colors border border-transparent hover:border-slate-200"
              >
                <ChevronRight className="w-5 h-5 text-slate-600" />
              </button>
            </div>

            {/* Tabs Navigation (Only shown if multiple clauses) */}
            {selectedClauses.length > 1 && (
              <div className="flex-none bg-white border-b border-slate-200 overflow-x-auto [&::-webkit-scrollbar]:hidden [-ms-overflow-style:none] [scrollbar-width:none]">
                <div className="flex px-4 min-w-max">
                  {selectedClauses.map((clause, index) => (
                    <button
                      key={clause.cid}
                      onClick={() => setActiveTabIndex(index)}
                      className={cn(
                        "px-5 py-4 text-[14px] font-black whitespace-nowrap transition-all relative border-b-2",
                        activeTabIndex === index
                          ? "text-[#203b6d] border-[#203b6d]"
                          : "text-slate-400 border-transparent hover:text-slate-600",
                      )}
                    >
                      <span className="flex items-center gap-2">
                        위험 {index + 1}
                        <span className="opacity-50 text-[10px] font-medium max-w-[120px] truncate">
                          {clause.tagName}
                        </span>
                      </span>
                    </button>
                  ))}
                </div>
              </div>
            )}

            {/* Content Area */}
            <div className="flex-1 overflow-y-auto">
              <div className="p-6">
                <AnimatePresence mode="wait">
                  {!activeClause ? (
                    <div className="text-center py-12">
                      <p className="text-sm text-slate-400 font-bold">
                        이 페이지에는 독소조항이 없습니다.
                      </p>
                    </div>
                  ) : (
                    <motion.div
                      key={activeClause.cid}
                      initial={{ opacity: 0, y: 10 }}
                      animate={{ opacity: 1, y: 0 }}
                      exit={{ opacity: 0, y: -10 }}
                      transition={{ duration: 0.2 }}
                      className="space-y-10 pb-10"
                    >
                      {/* 1. Original Clause Section - Sharp & Defined */}
                      <div className="rounded-none overflow-hidden border border-slate-200 shadow-sm">
                        <div className="bg-slate-800 px-4 py-2.5 flex items-center gap-2">
                          <FileText className="w-4 h-4 text-white" />
                          <span className="text-[12px] font-black text-white uppercase tracking-wider">
                            원문 조항
                          </span>
                        </div>
                        <div className="bg-slate-50 p-5">
                          <h4 className="text-[15px] font-bold text-slate-900 leading-[1.6]">
                            {renderAnalysisContent(activeClause.text)}
                          </h4>
                        </div>
                      </div>

                      {/* 2. AI Analysis Section - High Contrast Warning */}
                      <div className="rounded-none overflow-hidden border border-red-100 shadow-sm">
                        <div className="bg-red-700 px-4 py-2.5 flex items-center justify-between">
                          <div className="flex items-center gap-2">
                            <ShieldAlert className="w-4 h-4 text-white" />
                            <span className="text-[12px] font-black text-white uppercase tracking-wider">
                              AI 위험 분석
                            </span>
                          </div>
                          <span className="text-[10px] font-black text-red-100 uppercase tracking-widest">
                            {activeClause.tagName}
                          </span>
                        </div>
                        <div className="bg-white p-5">
                          <div className="text-[15px] text-slate-700 font-medium leading-[1.7]">
                            {renderAnalysisContent(activeClause.aiAnalysis)}
                          </div>
                        </div>
                      </div>

                      {/* 3. Negotiation Guide Section - Solid Action Card */}
                      <div className="rounded-none overflow-hidden border border-slate-200 shadow-sm">
                        <div className="bg-[#203b6d] px-4 py-2.5 flex items-center gap-2">
                          <Lightbulb className="w-4 h-4 text-white" />
                          <span className="text-[12px] font-black text-white uppercase tracking-wider">
                            추천 협상 가이드
                          </span>
                        </div>
                        <div className="bg-slate-50 p-6 sm:p-8 relative">
                          <Quote className="absolute top-4 left-4 w-6 h-6 text-slate-200 rotate-180" />
                          <div className="text-[15px] text-slate-800 font-bold leading-[1.7] relative z-10 px-4">
                            {renderAnalysisContent(
                              activeClause.negotiationScript,
                            )}
                          </div>
                          <Quote className="absolute bottom-4 right-4 w-6 h-6 text-slate-200" />
                        </div>
                      </div>
                    </motion.div>
                  )}
                </AnimatePresence>
              </div>
            </div>
          </motion.div>
        </>
      )}
    </AnimatePresence>
  );
};

export default ToxicClauseDrawer;
