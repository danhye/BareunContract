import { useState, useEffect } from "react";
import { motion, AnimatePresence } from "framer-motion";
import { ChevronRight, Quote } from "lucide-react";
import { cn } from "../../lib/utils";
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
            className="absolute left-0 top-0 bottom-0 w-[85%] max-w-md bg-white shadow-2xl z-[110] flex flex-col"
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
              <div className="flex-none bg-slate-50 border-b border-slate-200 overflow-x-auto [&::-webkit-scrollbar]:hidden [-ms-overflow-style:none] [scrollbar-width:none]">
                <div className="flex px-4">
                  {selectedClauses.map((clause, index) => (
                    <button
                      key={clause.cid}
                      onClick={() => setActiveTabIndex(index)}
                      className={cn(
                        "px-4 py-3 text-xs font-black whitespace-nowrap transition-all relative border-b-2",
                        activeTabIndex === index
                          ? "text-[#203b6d] border-[#203b6d]"
                          : "text-slate-400 border-transparent hover:text-slate-600",
                      )}
                    >
                      위험 {index + 1}
                      <span className="ml-1 opacity-50 text-[10px]">
                        {clause.tagName}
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
                      className="space-y-6"
                    >
                      {/* Clause Text Card */}
                      <div className="bg-slate-50 border border-slate-200 p-5 space-y-4">
                        <div className="flex items-center space-x-2">
                          <span className="inline-block px-2.5 py-1 bg-[#8e3e63] text-white text-[10px] font-black uppercase tracking-wider">
                            {activeClause.tagName}
                          </span>
                          <span className="text-[10px] font-black text-slate-400 uppercase tracking-widest">
                            No.{activeTabIndex + 1}
                          </span>
                        </div>
                        <h4 className="text-[15px] font-black text-[#203b6d] leading-relaxed break-keep">
                          "{activeClause.text}"
                        </h4>
                      </div>

                      {/* AI Analysis section */}
                      <div className="px-1 space-y-3">
                        <div className="flex items-center space-x-2">
                          <div className="w-1.5 h-1.5 bg-blue-500" />
                          <h5 className="text-[11px] font-black text-slate-500 uppercase tracking-widest">
                            AI 위험 분석
                          </h5>
                        </div>
                        <div className="bg-blue-50/50 p-5 border border-blue-100/50">
                          <p className="text-[14px] text-slate-700 font-medium leading-relaxed break-keep">
                            {activeClause.aiAnalysis}
                          </p>
                        </div>
                      </div>

                      {/* Negotiation Script section */}
                      <div className="px-1 space-y-3">
                        <div className="flex items-center space-x-2">
                          <div className="w-1.5 h-1.5 bg-slate-700" />
                          <h5 className="text-[11px] font-black text-slate-500 uppercase tracking-widest">
                            추천 협상 가이드
                          </h5>
                        </div>
                        <div className="bg-slate-50/50 border border-slate-200/40 p-10 flex flex-col items-center justify-center text-center shadow-[0_2px_12px_rgba(0,0,0,0.02)]">
                          <div className="relative">
                            <Quote className="absolute -top-3 -left-6 w-5 h-5 text-slate-200 fill-slate-200 rotate-180" />
                            <p className="text-[14px] text-slate-800 font-bold leading-relaxed px-4 break-keep">
                              {activeClause.negotiationScript}
                            </p>
                            <Quote className="absolute -bottom-3 -right-6 w-5 h-5 text-slate-200 fill-slate-200" />
                          </div>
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
