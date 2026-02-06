import { motion, AnimatePresence } from "framer-motion";
import { AlertTriangle, Download, ChevronRight } from "lucide-react";

interface CompletionModalProps {
    isOpen: boolean;
    onClose: () => void;
    onConfirm: () => void;
    onDownloadReport: () => void;
    onDownloadContract: () => void;
}

const CompletionModal = ({
    isOpen,
    onClose,
    onConfirm,
    onDownloadReport,
    onDownloadContract,
}: CompletionModalProps) => {
    return (
        <AnimatePresence>
            {isOpen && (
                <div className="fixed inset-0 z-[100] flex items-center justify-center p-6">
                    <motion.div
                        initial={{ opacity: 0 }}
                        animate={{ opacity: 1 }}
                        exit={{ opacity: 0 }}
                        onClick={onClose}
                        className="absolute inset-0 bg-slate-900/40 backdrop-blur-[2px]"
                    />
                    <motion.div
                        initial={{ opacity: 0, scale: 0.9, y: 20 }}
                        animate={{ opacity: 1, scale: 1, y: 0 }}
                        exit={{ opacity: 0, scale: 0.9, y: 20 }}
                        className="relative w-full max-w-sm bg-white rounded-[28px] shadow-2xl overflow-hidden border border-slate-100 p-6"
                    >
                        <div className="flex flex-col items-center text-center">
                            <div className="p-3 bg-rose-50 rounded-2xl mb-4 border border-rose-100">
                                <AlertTriangle className="w-8 h-8 text-rose-600" />
                            </div>

                            <h3 className="text-xl font-black text-slate-900 mb-2">
                                정말 완료하시겠습니까?
                            </h3>

                            <p className="text-sm text-slate-500 font-bold leading-relaxed mb-6 px-2 break-keep">
                                다음 단계로 이동하면{" "}
                                <span className="text-rose-600">다시 현재 페이지로 돌아올 수 없으며</span>
                                , 분석 결과를 다운로드할 수 없습니다.
                            </p>

                            {/* Internal Download Buttons */}
                            <div className="w-full space-y-2 mb-8">
                                <button
                                    onClick={onDownloadReport}
                                    className="w-full flex items-center justify-between px-4 py-3 bg-slate-50 hover:bg-slate-100 border border-slate-200 rounded-xl transition-all group"
                                >
                                    <div className="flex items-center space-x-3">
                                        <div className="p-2 bg-white rounded-lg border border-slate-200 shadow-sm group-hover:border-blue-200 transition-colors">
                                            <Download className="w-4 h-4 text-slate-600 group-hover:text-blue-600" />
                                        </div>
                                        <span className="text-sm font-bold text-slate-700">분석 리포트 받기</span>
                                    </div>
                                    <ChevronRight className="w-4 h-4 text-slate-300" />
                                </button>

                                <button
                                    onClick={onDownloadContract}
                                    className="w-full flex items-center justify-between px-4 py-3 bg-slate-50 hover:bg-slate-100 border border-slate-200 rounded-xl transition-all group"
                                >
                                    <div className="flex items-center space-x-3">
                                        <div className="p-2 bg-white rounded-lg border border-slate-200 shadow-sm group-hover:border-blue-200 transition-colors">
                                            <Download className="w-4 h-4 text-slate-600 group-hover:text-blue-600" />
                                        </div>
                                        <span className="text-sm font-bold text-slate-700">
                                            하이라이트 계약서 받기
                                        </span>
                                    </div>
                                    <ChevronRight className="w-4 h-4 text-slate-300" />
                                </button>
                            </div>

                            {/* Final Action Buttons */}
                            <div className="w-full flex gap-3">
                                <button
                                    onClick={onClose}
                                    className="flex-1 py-4 bg-white border border-slate-200 text-slate-500 font-bold rounded-2xl hover:bg-slate-50 transition-all"
                                >
                                    취소
                                </button>
                                <button
                                    onClick={onConfirm}
                                    className="flex-1 py-4 bg-slate-900 text-white font-bold rounded-2xl hover:bg-black transition-all shadow-lg shadow-slate-200"
                                >
                                    완료하기
                                </button>
                            </div>
                        </div>
                    </motion.div>
                </div>
            )}
        </AnimatePresence>
    );
};

export default CompletionModal;
