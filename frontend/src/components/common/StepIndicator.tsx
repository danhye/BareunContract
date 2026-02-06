import { motion } from "framer-motion";
import { Check } from "lucide-react";
import { cn } from "../../lib/utils";

interface StepIndicatorProps {
  currentStep: number;
  totalSteps: number;
  labels?: string[];
}

const StepIndicator = ({
  currentStep,
  totalSteps,
  labels,
}: StepIndicatorProps) => {
  return (
    <div className="w-full px-6 pt-4 pb-6 bg-white z-10 select-none">
      <div className="relative flex items-center justify-between">
        {/* Background Grey Line */}
        <div className="absolute left-0 top-1/2 -translate-y-1/2 w-full h-[2px] bg-slate-100 rounded-full z-0" />

        {/* Blue Progress Line */}
        <motion.div
          className="absolute left-0 top-1/2 -translate-y-1/2 h-[2px] bg-blue-600 rounded-full z-0 origin-left"
          initial={{ scaleX: 0 }}
          animate={{ scaleX: (currentStep - 1) / (totalSteps - 1) }}
          transition={{ duration: 0.5, ease: "easeInOut" }}
          style={{ width: "100%" }}
        />

        {/* Steps */}
        {Array.from({ length: totalSteps }).map((_, index) => {
          const stepNum = index + 1;
          const isActive = stepNum === currentStep;
          const isCompleted = stepNum < currentStep;
          const isUpcoming = stepNum > currentStep;

          return (
            <div
              key={index}
              className="relative z-10 flex flex-col items-center justify-center group cursor-default"
            >
              {/* Indicator Container - Fixed height for alignment */}
              <div className="h-4 flex items-center justify-center">
                <motion.div
                  initial={false}
                  animate={{
                    scale: isActive ? 1.1 : 1,
                    backgroundColor:
                      isActive || isCompleted ? "#2563eb" : "#ffffff",
                    borderColor:
                      isActive || isCompleted ? "#2563eb" : "#e2e8f0",
                  }}
                  transition={{ duration: 0.3 }}
                  className={cn(
                    "rounded-full flex items-center justify-center transition-all duration-300",
                    // Active & Completed: Size 4 (16px)
                    (isActive || isCompleted) && "w-2.5 h-2.5 border-[2px]",
                    // Active: Add shadow/ring
                    isActive && "shadow-[0_0_0_3px_rgba(37,99,235,0.2)]",
                    // Upcoming: Empty Circle
                    isUpcoming &&
                      "w-3 h-3 bg-white border-[2px] border-slate-200",
                  )}
                >
                  {/* Check Icon for Completed */}
                  {isCompleted && (
                    <Check className="w-2.5 h-2.5 text-white" strokeWidth={4} />
                  )}
                </motion.div>
              </div>

              {/* Label */}
              {labels && labels[index] && (
                <span
                  className={cn(
                    "absolute top-6 text-[9px] whitespace-nowrap transition-all duration-300",
                    isActive
                      ? "font-bold text-blue-600 translate-y-0 opacity-100"
                      : "font-medium text-slate-400 translate-y-0",
                  )}
                >
                  {labels[index]}
                </span>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default StepIndicator;
