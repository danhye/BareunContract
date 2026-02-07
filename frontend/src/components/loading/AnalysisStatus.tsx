import { motion, AnimatePresence } from "framer-motion";
import { CheckCircle2, Loader2 } from "lucide-react";
import { LOADING_STEPS, ANALYSIS_CHECKLIST } from "../../constants/analysis";

interface AnalysisStatusProps {
  currentStepIndex: number;
  currentLoopIndex: number;
  isChecked: boolean;
  isCompleted: boolean;
}

export const AnalysisStatus = ({
  currentStepIndex,
  currentLoopIndex,
  isChecked,
  isCompleted,
}: AnalysisStatusProps) => {
  return (
    <div className="flex flex-col items-center w-full space-y-1">
      <div className="text-center w-full mb-12 h-16 flex flex-col items-center justify-center">
        <AnimatePresence mode="wait">
          {isCompleted ? (
            <motion.div
              key="completed"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
            >
              <h2 className="text-2xl font-black text-emerald-600 tracking-tight">
                분석이 완료되었습니다
              </h2>
              <p className="text-sm text-slate-400 font-bold mt-1">
                결과 리포트를 준비하고 있어요
              </p>
            </motion.div>
          ) : (
            <motion.div
              key={currentStepIndex}
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -10 }}
              className="space-y-3 flex flex-col items-center"
            >
              <h2 className="text-[28px] font-black text-[#203b6d] tracking-tight leading-tight">
                {LOADING_STEPS[currentStepIndex]}
              </h2>

              {currentStepIndex === 1 || currentStepIndex === 2 ? (
                <motion.div
                  key={`checklist-${currentLoopIndex}`}
                  initial={{ opacity: 0, scale: 0.95 }}
                  animate={{ opacity: 1, scale: 1 }}
                  exit={{ opacity: 0, scale: 0.95 }}
                  className="flex items-center space-x-2 bg-slate-50 px-4 py-1.5 rounded-full border border-slate-100/50"
                >
                  {isChecked ? (
                    <CheckCircle2 className="w-3.5 h-3.5 text-green-500" />
                  ) : (
                    <motion.div
                      animate={{ rotate: 360 }}
                      transition={{
                        duration: 1.5,
                        repeat: Infinity,
                        ease: "linear",
                      }}
                    >
                      <Loader2 className="w-3.5 h-3.5 text-slate-400" />
                    </motion.div>
                  )}
                  <span className="text-xs font-bold text-slate-500">
                    {ANALYSIS_CHECKLIST[currentLoopIndex]}
                  </span>
                </motion.div>
              ) : (
                <motion.p
                  initial={{ opacity: 0 }}
                  animate={{ opacity: [0.4, 1, 0.4] }}
                  transition={{
                    duration: 3.5,
                    repeat: Infinity,
                    ease: "easeInOut",
                  }}
                  className="text-xs text-slate-300 font-bold"
                >
                  AI 변호사가 꼼꼼하게 살펴보고 있어요
                </motion.p>
              )}
            </motion.div>
          )}
        </AnimatePresence>
      </div>
    </div>
  );
};
