import { motion, AnimatePresence } from "framer-motion";
import { AlertCircle, HelpCircle, X } from "lucide-react";
import { useModalStore } from "../../store/useModalStore";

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
            <div className="p-6 pt-8 flex flex-col items-center text-center">
              <div
                className={`p-4 rounded-2xl mb-4 ${options.type === "confirm" ? "bg-blue-50 text-blue-600" : "bg-orange-50 text-orange-600"}`}
              >
                {options.type === "confirm" ? (
                  <HelpCircle className="w-8 h-8" />
                ) : (
                  <AlertCircle className="w-8 h-8" />
                )}
              </div>

              {options.title && (
                <h3 className="text-xl font-bold text-slate-800 mb-2">
                  {options.title}
                </h3>
              )}

              <p className="text-slate-600 leading-relaxed whitespace-pre-wrap">
                {options.message}
              </p>
            </div>

            <div className="p-4 bg-slate-50/50 flex gap-3">
              {options.type === "confirm" && (
                <button
                  onClick={handleCancel}
                  className="flex-1 py-3.5 px-4 rounded-2xl font-semibold text-slate-600 hover:bg-slate-100 active:bg-slate-200 transition-colors"
                >
                  {options.cancelText || "취소"}
                </button>
              )}
              <button
                onClick={handleConfirm}
                className={`flex-1 py-3.5 px-4 rounded-2xl font-bold text-white shadow-lg transition-all active:scale-[0.98] ${
                  options.type === "confirm"
                    ? "bg-blue-600 hover:bg-blue-700 shadow-blue-200"
                    : "bg-slate-800 hover:bg-slate-900 shadow-slate-200"
                }`}
              >
                {options.confirmText || "확인"}
              </button>
            </div>
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );
};

export default GlobalModal;
