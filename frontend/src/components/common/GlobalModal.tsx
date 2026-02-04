import { motion, AnimatePresence } from "framer-motion";
import {
  AlertCircle,
  HelpCircle,
  Hammer,
  MapPin,
  AlertTriangle,
  Shield,
  Megaphone,
  Info,
  Lightbulb,
} from "lucide-react";
import { useModalStore } from "../../store/useModalStore";
import { cn } from "../../lib/utils";

const GlobalModal = () => {
  const { isOpen, options, closeModal } = useModalStore();

  const handleConfirm = () => {
    options.onConfirm?.();
    closeModal();
  };

  const handleCancel = () => {
    options.onCancel?.();
    closeModal();
  };

  const renderTipIcon = (iconName?: string, className?: string) => {
    const cls = className || "w-8 h-8";
    switch (iconName) {
      case "Hammer":
        return <Hammer className={cls} />;
      case "MapPin":
        return <MapPin className={cls} />;
      case "AlertTriangle":
        return <AlertTriangle className={cls} />;
      case "Shield":
        return <Shield className={cls} />;
      case "Megaphone":
        return <Megaphone className={cls} />;
      case "Info":
        return <Info className={cls} />;
      default:
        return <Lightbulb className={cls} />;
    }
  };

  const getColorClass = (color?: string) => {
    switch (color) {
      case "rose":
        return "bg-rose-50 text-rose-600 border-rose-100/60";
      case "blue":
        return "bg-blue-50 text-blue-600 border-blue-100/60";
      case "amber":
        return "bg-amber-50 text-amber-600 border-amber-100/60";
      case "emerald":
        return "bg-emerald-50 text-emerald-600 border-emerald-100/60";
      case "indigo":
        return "bg-indigo-50 text-indigo-600 border-indigo-100/60";
      case "slate":
        return "bg-slate-50 text-slate-600 border-slate-100/60";
      default:
        return "bg-blue-50 text-blue-600 border-blue-100/60";
    }
  };

  return (
    <AnimatePresence>
      {isOpen && (
        <div className="fixed inset-0 z-[9999] flex items-center justify-center p-6">
          {/* Backdrop */}
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            onClick={handleCancel}
            className="absolute inset-0 bg-slate-900/40 backdrop-blur-[2px]"
          />

          {/* Modal Content */}
          <motion.div
            initial={{ opacity: 0, scale: 0.9, y: 20 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.9, y: 20 }}
            transition={{ type: "spring", damping: 25, stiffness: 300 }}
            className="relative w-full max-w-sm bg-white rounded-[28px] shadow-2xl overflow-hidden border border-slate-100"
          >
            {options.type === "tip" ? (
              /* Legal Tip Modal Style */
              <div className="p-8 flex flex-col items-center text-center space-y-4">
                <div
                  className={`p-4 rounded-3xl border-2 ${getColorClass(options.color)}`}
                >
                  {renderTipIcon(options.icon, "w-10 h-10")}
                </div>

                <div className="space-y-1">
                  <span className="text-xs font-black text-blue-600 uppercase tracking-widest">
                    Legal Research
                  </span>
                  <h3 className="text-2xl font-black text-slate-900">
                    {options.title}
                  </h3>
                </div>

                <div className="w-full bg-slate-50 rounded-2xl p-4 text-left border border-slate-100">
                  <span className="block text-[10px] font-black text-slate-400 mb-2">
                    관련 법령
                  </span>
                  <p className="text-xs font-bold text-slate-800 leading-tight">
                    {options.lawClause}
                  </p>
                </div>

                <p className="text-sm text-slate-600 font-medium leading-relaxed text-left whitespace-pre-line py-2">
                  {options.message}
                </p>

                <button
                  onClick={handleConfirm}
                  className={cn(
                    "w-full py-4 rounded-2xl font-black text-white transition-all active:scale-95 shadow-lg",
                    options.isCompleted
                      ? "bg-gradient-to-br from-emerald-400 to-emerald-500 shadow-emerald-200/50"
                      : options.color === "rose"
                        ? "bg-gradient-to-br from-rose-400 to-rose-500 shadow-rose-200/50"
                        : options.color === "emerald"
                          ? "bg-gradient-to-br from-emerald-400 to-emerald-500 shadow-emerald-200/50"
                          : "bg-slate-900 shadow-slate-200",
                  )}
                >
                  {options.isCompleted
                    ? "분석 완료! 결과 확인하기"
                    : options.confirmText || "이해했어요"}
                </button>
              </div>
            ) : (
              /* Original Alert/Confirm Style */
              <>
                <div className="p-6 pt-8 flex flex-col items-center text-center">
                  <div
                    className={cn(
                      "p-4 rounded-[20px] mb-5 border shadow-sm",
                      getColorClass(
                        options.color ||
                          (options.type === "confirm" ? "blue" : "rose"),
                      ),
                    )}
                  >
                    {options.type === "confirm" ? (
                      <HelpCircle className="w-7 h-7" />
                    ) : (
                      <AlertCircle className="w-7 h-7" />
                    )}
                  </div>

                  {options.title && (
                    <h3 className="text-xl font-extrabold text-slate-900 mb-2 leading-tight">
                      {options.title}
                    </h3>
                  )}

                  <p className="text-[15px] text-slate-500 font-medium leading-relaxed whitespace-pre-wrap px-2">
                    {options.message}
                  </p>
                </div>

                <div className="p-5 flex gap-3">
                  {options.type === "confirm" && (
                    <button
                      onClick={handleCancel}
                      className="flex-1 py-4 px-4 rounded-2xl font-bold text-slate-500 bg-white border border-slate-200 hover:bg-slate-50 hover:text-slate-600 transition-all active:scale-[0.98] shadow-sm"
                    >
                      {options.cancelText || "취소"}
                    </button>
                  )}
                  <button
                    onClick={handleConfirm}
                    className={cn(
                      "flex-1 py-4 px-4 rounded-2xl font-bold text-white transition-all active:scale-[0.98] shadow-lg",
                      options.color === "rose"
                        ? "bg-rose-600 hover:bg-rose-700 shadow-rose-200/40"
                        : options.color === "emerald"
                          ? "bg-emerald-600 hover:bg-emerald-700 shadow-emerald-200/40"
                          : options.color === "blue"
                            ? "bg-blue-600 hover:bg-blue-700 shadow-blue-200/40"
                            : "bg-slate-900 hover:bg-slate-800 shadow-slate-200/40",
                    )}
                  >
                    {options.confirmText || "확인"}
                  </button>
                </div>
              </>
            )}
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );
};

export default GlobalModal;
