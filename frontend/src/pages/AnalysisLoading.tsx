import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { motion, AnimatePresence } from "framer-motion";
import {
  Search,
  FileText,
  Lightbulb,
  CheckCircle2,
  Scan,
  BrainCircuit,
} from "lucide-react";
import { useStore } from "../store/useStore";
import { useContractQueries } from "../hooks/useContractQueries";

const TIPS = [
  {
    title: "인테리어 강요",
    content:
      "합리적 사유 없는 인테리어 공사 강요는 가맹사업법 위반 소지가 있습니다.",
  },
  {
    title: "영업지역 보호",
    content:
      "계약서에 영업지역이 명시되지 않으면 인근 동일 브랜드 출점을 막기 어렵습니다.",
  },
  {
    title: "부당한 위약금",
    content:
      "실제 손해를 과도하게 초과하는 위약금은 감액 대상이 될 수 있습니다.",
  },
  {
    title: "계약 갱신권",
    content:
      "특별한 사유가 없다면 가맹점주는 총 10년까지 계약 갱신을 요구할 수 있습니다.",
  },
  {
    title: "광고·판촉비",
    content:
      "사전 동의나 계약 근거 없는 광고·판촉비 청구는 문제가 될 수 있습니다.",
  },
  {
    title: "정보공개서",
    content:
      "계약 14일 전 정보공개서를 받지 못했다면 계약 취소를 검토할 수 있습니다.",
  },
];

const LOADING_STEPS = [
  "문서 구조 파악 중...",
  "위험 조항 스캔 중...",
  "법률 AI 분석 수행 중...",
  "분석 마무리 중...",
];

const AnalysisLoading = () => {
  const navigate = useNavigate();
  const { setIsAnalyzing, contractId, accessToken } = useStore();

  const { analysisQuery } = useContractQueries(contractId, accessToken);
  const analysisStatus = analysisQuery.data?.status;
  const isCompleted = analysisStatus === "COMPLETED";

  const [currentTipIndex, setCurrentTipIndex] = useState(0);
  const [currentStepIndex, setCurrentStepIndex] = useState(0);

  useEffect(() => {
    setIsAnalyzing(true);

    // 팁 롤링 인터벌 (4초마다 변경)
    const tipInterval = setInterval(() => {
      setCurrentTipIndex((prev) => (prev + 1) % TIPS.length);
    }, 4000);

    // 로딩 단계 텍스트 변경 (3초마다)
    const stepInterval = setInterval(() => {
      setCurrentStepIndex((prev) => {
        if (prev < LOADING_STEPS.length - 1) {
          return prev + 1;
        }
        return prev;
      });
    }, 3000);

    return () => {
      clearInterval(tipInterval);
      clearInterval(stepInterval);
    };
  }, [setIsAnalyzing]);

  useEffect(() => {
    if (isCompleted) {
      // 분석 완료 시 잠시 대기 후 이동 (애니메이션 여유)
      const timer = setTimeout(() => {
        navigate("/result");
      }, 1500);
      return () => clearTimeout(timer);
    }
  }, [isCompleted, navigate]);

  const renderStepIcon = () => {
    switch (currentStepIndex) {
      case 0: // 문서 구조 파악
        return (
          <motion.div
            key="step1"
            initial={{ opacity: 0, scale: 0.8 }}
            animate={{ opacity: 1, scale: 1 }}
            exit={{ opacity: 0, scale: 0.8 }}
            className="absolute z-20"
          >
            <Scan
              className="w-20 h-20 text-blue-600 drop-shadow-2xl"
              strokeWidth={2}
            />
          </motion.div>
        );
      case 1: // 위험 조항 스캔 (돋보기)
        return (
          <motion.div
            key="step2"
            initial={{ opacity: 0, scale: 0.8 }}
            animate={{
              opacity: 1,
              scale: 1,
              x: [-10, 10, -10],
              y: [-10, 10, -5],
            }}
            transition={{
              opacity: { duration: 0.3 },
              x: { duration: 2, repeat: Infinity, ease: "easeInOut" },
              y: { duration: 2, repeat: Infinity, ease: "easeInOut" },
            }}
            className="absolute z-20"
          >
            <Search
              className="w-20 h-20 text-purple-600 drop-shadow-2xl"
              strokeWidth={2}
            />
          </motion.div>
        );
      case 2: // 법률 AI 분석 (뇌/회로)
        return (
          <motion.div
            key="step3"
            initial={{ opacity: 0, scale: 0.8 }}
            animate={{ opacity: 1, scale: 1 }}
            exit={{ opacity: 0, scale: 0.8 }}
            className="absolute z-20"
          >
            <BrainCircuit
              className="w-20 h-20 text-indigo-600 drop-shadow-2xl animate-pulse"
              strokeWidth={2}
            />
          </motion.div>
        );
      default: // 마무리 (문서)
        return (
          <motion.div
            key="step4"
            initial={{ opacity: 0, scale: 0.8 }}
            animate={{ opacity: 1, scale: 1 }}
            exit={{ opacity: 0, scale: 0.8 }}
            className="absolute z-20"
          >
            <FileText
              className="w-20 h-20 text-slate-600 drop-shadow-2xl"
              strokeWidth={2}
            />
          </motion.div>
        );
    }
  };

  return (
    <div className="fixed inset-0 h-screen w-screen bg-gray-100 flex items-center justify-center overflow-hidden">
      <div className="w-full h-full max-w-md bg-slate-50 relative shadow-2xl flex flex-col items-center justify-center overflow-hidden">
        {/* Background Ambience */}
        <div className="absolute inset-0 z-0">
          <div className="absolute top-10 left-10 w-64 h-64 bg-blue-100/40 rounded-full blur-3xl animate-pulse" />
          <div className="absolute bottom-10 right-10 w-80 h-80 bg-indigo-100/40 rounded-full blur-3xl animate-pulse delay-1000" />
        </div>

        <div className="relative z-10 w-full max-w-md h-full px-6 flex flex-col justify-between items-center py-12">
          {/* Top Section: Centered Icon & Text */}
          <div className="flex-1 w-full flex flex-col items-center justify-center space-y-6">
            {/* 1. Main Animation Area */}
            <div className="relative w-40 h-40 flex items-center justify-center">
              <AnimatePresence mode="wait">
                {!isCompleted ? (
                  // --- Analyzing State Icons ---
                  <motion.div
                    key="analyzing-container"
                    exit={{
                      opacity: 0,
                      scale: 0.5,
                      transition: { duration: 0.3 },
                    }}
                    className="relative w-full h-full flex items-center justify-center"
                  >
                    {/* Background Document Icon (Static base) */}
                    <div className="absolute inset-0 flex items-center justify-center opacity-30 scale-110">
                      <div className="w-32 h-32 bg-white rounded-3xl border border-blue-100 shadow-inner flex items-center justify-center">
                        <div className="w-20 h-2 bg-slate-100 rounded mb-20 ml-2" />
                      </div>
                    </div>

                    {/* Dynamic Icons changing by step */}
                    {renderStepIcon()}
                  </motion.div>
                ) : (
                  // --- Completed State Icon (Success) ---
                  <motion.div
                    key="completed-icon"
                    initial={{ scale: 0, opacity: 0, rotate: -180 }}
                    animate={{ scale: 1, opacity: 1, rotate: 0 }}
                    transition={{ type: "spring", stiffness: 200, damping: 15 }}
                    className="relative z-30 flex items-center justify-center bg-white p-4 rounded-full shadow-2xl shadow-green-200"
                  >
                    <CheckCircle2
                      className="w-24 h-24 text-green-500 fill-green-50"
                      strokeWidth={1.5}
                    />
                  </motion.div>
                )}
              </AnimatePresence>
            </div>

            {/* 2. Main Status Text */}
            <div className="text-center space-y-2 h-20">
              <AnimatePresence mode="wait">
                {analysisStatus === "COMPLETED" ? (
                  <motion.div
                    key="completed"
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0, y: -10 }}
                  >
                    <h2 className="text-2xl font-bold text-green-600 tracking-tight">
                      분석이 완료되었습니다!
                    </h2>
                    <p className="text-sm text-slate-500 font-medium">
                      잠시 후 결과 화면으로 이동합니다...
                    </p>
                  </motion.div>
                ) : (
                  <motion.div
                    key={currentStepIndex}
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0, y: -10 }}
                    transition={{ duration: 0.3 }}
                  >
                    <h2 className="text-2xl font-bold text-slate-800 tracking-tight">
                      {LOADING_STEPS[currentStepIndex]}
                    </h2>
                    <p className="text-sm text-slate-500 font-medium animate-pulse">
                      AI 변호사가 꼼꼼하게 살펴보고 있어요
                    </p>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          </div>

          {/* 3. Rotating Legal Tips (Bottom aligned) */}
          <div className="w-11/12 pb-8">
            <div className="flex items-center space-x-2 mb-3 px-1">
              <Lightbulb className="w-4 h-4 text-amber-500" />
              <span className="text-xs font-bold text-slate-500 uppercase tracking-wider">
                가맹점주를 위한 한 줄 법률 팁
              </span>
            </div>

            <div className="relative h-28 bg-white/60 backdrop-blur-md border border-slate-200/60 rounded-2xl shadow-sm overflow-hidden p-5">
              <AnimatePresence mode="wait">
                <motion.div
                  key={currentTipIndex}
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -10 }}
                  transition={{ duration: 0.4 }}
                  className="absolute inset-0 p-5 flex flex-col justify-center"
                >
                  <span className="inline-block text-xs font-bold text-blue-600 mb-1">
                    {TIPS[currentTipIndex].title}
                  </span>
                  <p className="text-sm text-slate-700 font-medium leading-relaxed">
                    {TIPS[currentTipIndex].content}
                  </p>
                </motion.div>
              </AnimatePresence>

              {/* Progress Indicators for Tips */}
              <div className="absolute bottom-3 right-4 flex space-x-1.5">
                {TIPS.map((_, idx) => (
                  <div
                    key={idx}
                    className={`h-1 rounded-full transition-all duration-300 ${
                      idx === currentTipIndex
                        ? "w-4 bg-blue-500"
                        : "w-1 bg-slate-300"
                    }`}
                  />
                ))}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default AnalysisLoading;
