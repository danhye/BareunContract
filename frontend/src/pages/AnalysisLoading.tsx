import { useEffect, useState, useRef, useCallback } from "react";
import { useNavigate } from "react-router-dom";
import { motion, AnimatePresence } from "framer-motion";
import {
  Search,
  FileText,
  Lightbulb,
  CheckCircle2,
  Scan,
  BrainCircuit,
  Hammer,
  MapPin,
  AlertTriangle,
  Shield,
  Megaphone,
  Info,
  PenTool,
  Loader2,
} from "lucide-react";
import { useStore } from "../store/useStore";
import { useModalStore } from "../store/useModalStore";
import { useContractQueries } from "../hooks/useContractQueries";
import AnalysisError from "../components/AnalysisError";
import { TIPS, LOADING_STEPS, FINAL_LOOPS } from "../constants/analysis";

const AnalysisLoading = () => {
  const navigate = useNavigate();

  // 개별 selector로 변경하여 메모리 참조 및 렌더링 최적화
  const contractId = useStore((state) => state.contractId);
  const accessToken = useStore((state) => state.accessToken);
  const setIsAnalyzing = useStore((state) => state.setIsAnalyzing);
  const resetAnalysisData = useStore((state) => state.resetAnalysisData);

  const { isOpen: isGlobalModalOpen, showTip, showConfirm } = useModalStore();

  // 렌더링 확인용 로그
  console.log("🔄 [AnalysisLoading] Render:", { contractId, accessToken });
  const isLeavingRef = useRef(false);

  const { analysisQuery, cancelMutation } = useContractQueries(
    contractId,
    accessToken,
  );
  const analysisStatus = analysisQuery.data?.status;
  const isCompleted = analysisStatus === "COMPLETED";
  const isError = analysisQuery.isError;

  // 언마운트 시 최신 값을 참조하기 위한 Ref
  const stateRef = useRef({
    contractId,
    accessToken,
    isCompleted,
    isError,
    isLeaving: false,
  });
  useEffect(() => {
    stateRef.current = {
      contractId,
      accessToken,
      isCompleted,
      isError,
      isLeaving: isLeavingRef.current,
    };
  }, [contractId, accessToken, isCompleted, isError]);

  const [currentTipIndex, setCurrentTipIndex] = useState(0);
  const [currentStepIndex, setCurrentStepIndex] = useState(0);
  const [currentLoopIndex, setCurrentLoopIndex] = useState(0);
  const [isChecked, setIsChecked] = useState(false);

  useEffect(() => {
    setIsAnalyzing(true);

    // 알림 권한 요청
    if ("Notification" in window && Notification.permission === "default") {
      Notification.requestPermission();
    }

    const tipInterval = setInterval(() => {
      if (!isGlobalModalOpen) {
        setCurrentTipIndex((prev) => (prev + 1) % TIPS.length);
      }
    }, 6000);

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
  }, [setIsAnalyzing, isGlobalModalOpen]);

  // [1단계] 탭 이탈 방지 경고 (브라우저 종료/새로고침)
  useEffect(() => {
    const handleBeforeUnload = (e: BeforeUnloadEvent) => {
      if (!isCompleted && !isError && !isLeavingRef.current) {
        e.preventDefault();
        e.returnValue = "";
        return "";
      }
    };

    window.addEventListener("beforeunload", handleBeforeUnload);

    // [2단계] 실제 탭 닫기/새로고침 시 서버에 취소 요청 (Unload 시 keepalive 사용)
    const handleUnload = () => {
      // 컴포넌트 변수 대신 호출 시점의 최신 스토어 상태 사용
      const state = useStore.getState();
      const cid = state.contractId || contractId;
      const token = state.accessToken || accessToken;

      if (!isCompleted && !isError && cid && token) {
        const url = `/api/contracts/${cid}/cancel`;
        // fetch keepalive를 사용하여 탭이 닫혀도 요청이 전송되도록 함
        fetch(url, {
          method: "POST",
          headers: {
            "X-ACCESS-TOKEN": token,
          },
          keepalive: true,
        });
      }
    };

    window.addEventListener("unload", handleUnload);

    return () => {
      window.removeEventListener("beforeunload", handleBeforeUnload);
      window.removeEventListener("unload", handleUnload);
    };
  }, [isCompleted, isError, contractId, accessToken]);

  // [3단계] SPA 내비게이션으로 인한 언마운트 시 처리 (Refs 사용)
  // React Strict Mode (Dev)에서 진입 시 바로 취소되는 것을 방지하기 위해
  // 실제 경로가 바뀌었는지 확인하는 로직을 추가합니다.
  useEffect(() => {
    return () => {
      const { isCompleted: done, isError: err, isLeaving } = stateRef.current;

      // 명시적 이탈(confirm 모달)이나 완료/에러 상태가 아닐 때만 실행
      if (!done && !err && !isLeaving) {
        // 실제 스토어의 최종 상태를 확인하여 취소 여부 결정
        const state = useStore.getState();

        // [수정] SPA 이동 시에는 보통 pathname이 바뀌어 있습니다.
        // Strict Mode에서의 가짜 언마운트 시에는 pathname이 여전히 /analysis-loading일 확률이 높습니다.
        const actualPath = window.location.pathname;
        const isActuallyNavigating = actualPath !== "/analysis-loading";

        if (
          state.isAnalyzing &&
          state.contractId &&
          state.accessToken &&
          isActuallyNavigating
        ) {
          console.log(
            "🏃 [AnalysisLoading] SPA 내비게이션 이탈 감지 (%s). 분석 중단 프로세스 실행",
            actualPath,
          );
          fetch(`/api/contracts/${state.contractId}/cancel`, {
            method: "POST",
            headers: { "X-ACCESS-TOKEN": state.accessToken },
            keepalive: true,
          });
          // 타임아웃 없이 즉시 상태 초기화
          state.resetAnalysisData();
        } else if (state.isAnalyzing && !isActuallyNavigating) {
          console.log(
            "🛠️ [AnalysisLoading] Strict Mode 또는 새로고침 감지. 취소 요청을 스킵합니다.",
          );
        }
      }
    };
  }, []); // 오직 언마운트 시점에만 실행

  const handleAttemptExit = useCallback(() => {
    showConfirm({
      title: "분석을 중단하시겠습니까?",
      message: "지금 페이지를 벗어나시면 분석이 중단될 수 있습니다.",
      confirmText: "계속 분석하기",
      cancelText: "페이지 이탈하기",
      onCancel: async () => {
        isLeavingRef.current = true;

        console.log(
          "🛑 [AnalysisLoading] onCancel 트리거됨. 이탈 프로세스 시작",
        );
        localStorage.setItem(
          "DEBUG_CANCEL_STATUS",
          "PROCESS_STARTED_" + new Date().toISOString(),
        );

        // 서버에 분석 취소 요청 (React Query Mutation 사용)
        if (contractId && accessToken) {
          try {
            console.log("📡 [AnalysisLoading] 취소 API 요청 중...", {
              contractId,
            });
            localStorage.setItem(
              "DEBUG_CANCEL_STATUS",
              "REQUEST_SENT_" + new Date().toISOString(),
            );
            await cancelMutation.mutateAsync();
            localStorage.setItem(
              "LAST_CANCEL_SUCCESS",
              "SUCCESS_" + contractId + "_" + new Date().toLocaleTimeString(),
            );
            console.log("✅ [AnalysisLoading] 취소 API 성공 응답 수신");
            localStorage.setItem(
              "DEBUG_CANCEL_STATUS",
              "SUCCESS_" + new Date().toISOString(),
            );
          } catch (error: any) {
            console.error("❌ [AnalysisLoading] Cancellation failed:", error);
            localStorage.setItem(
              "DEBUG_CANCEL_STATUS",
              "FAILED_" +
                (error?.message || "unknown") +
                "_" +
                new Date().toISOString(),
            );
            localStorage.setItem(
              "LAST_CANCEL_SUCCESS",
              "FAILED_" +
                (error?.message || "unknown") +
                "_" +
                new Date().toLocaleTimeString(),
            );
          }
        } else {
          console.warn(
            "⚠️ [AnalysisLoading] 아직 계약 ID가 생성되지 않았습니다. (업로드 중일 수 있음)",
            { contractId, accessToken },
          );
          localStorage.setItem(
            "DEBUG_CANCEL_STATUS",
            "SKIPPED_ID_NOT_READY_" + new Date().toISOString(),
          );
        }

        // 분석 데이터 초기화
        resetAnalysisData();

        // [검증용] 이동 전 잠깐 멈춤 또는 로그 남김
        console.log(
          "🏠 [AnalysisLoading] 홈으로 이동합니다. (Home 페이지 콘솔에서 결과를 확인하세요)",
        );
        // 원복: 홈페이지로 이동
        window.location.replace("/");
      },
    });
  }, [showConfirm, contractId, accessToken, cancelMutation, resetAnalysisData]);

  // 팝업 핸들러의 최신 상태를 유지하기 위한 Ref
  const exitHandlerRef = useRef(handleAttemptExit);
  useEffect(() => {
    exitHandlerRef.current = handleAttemptExit;
  }, [handleAttemptExit]);

  const hasInitializedTrapRef = useRef(false);

  // [4단계] 히스토리 트랩 (뒤로가기 방지)
  useEffect(() => {
    // 분석 완료/에러 시에는 트랩을 걸지 않음
    if (isCompleted || isError) return;

    // 진입 시 딱 한 번만 더미 상태를 쌓음
    if (!hasInitializedTrapRef.current) {
      console.log("⚓ [AnalysisLoading] 히스토리 트랩 초기 활성화");
      window.history.pushState(null, "", window.location.href);
      hasInitializedTrapRef.current = true;
    }

    const handlePopState = () => {
      // 명시적으로 이탈 중인 경우 트랩 무시
      if (isLeavingRef.current) return;

      console.log("🔙 [AnalysisLoading] 뒤로가기 시도 감지. 트랩 작동.");
      // 다시 더미 상태를 추가하여 현재 페이지 유지
      window.history.pushState(null, "", window.location.href);

      // 모달을 띄울 때 약간의 지연을 주어 브라우저 이벤트 흐름과 충돌 방지
      setTimeout(() => {
        exitHandlerRef.current();
      }, 50);
    };

    window.addEventListener("popstate", handlePopState);
    return () => {
      window.removeEventListener("popstate", handlePopState);
    };
  }, [isCompleted, isError]); // 분석 상태가 COMPLETED/ERROR로 바뀔 때만 리스너 정리

  // 1. 체크 표시 로직 (순차적 처리)
  useEffect(() => {
    if (currentStepIndex !== 4) return;

    if (currentLoopIndex === FINAL_LOOPS.length - 1) {
      // 마지막 항목: 실제 분석이 완료될 때까지 로딩
      setIsChecked(isCompleted);
    } else {
      // 일반 항목: 2초 로딩 후 체크
      setIsChecked(false);
      const timer = setTimeout(() => {
        setIsChecked(true);
      }, 2000);
      return () => clearTimeout(timer);
    }
  }, [currentLoopIndex, currentStepIndex, isCompleted]);

  // 2. 다음 항목으로 넘어가는 로직 (체크 완료 후 1.5초 대기)
  useEffect(() => {
    if (currentStepIndex !== 4) return;

    if (isChecked && currentLoopIndex < FINAL_LOOPS.length - 1) {
      const timer = setTimeout(() => {
        setIsChecked(false);
        setCurrentLoopIndex((prev) => prev + 1);
      }, 1500);
      return () => clearTimeout(timer);
    }
  }, [isChecked, currentLoopIndex, currentStepIndex]);

  useEffect(() => {
    // 분석 완료되었고, 모달이 닫혀있을 때만 이동
    if (isCompleted && !isGlobalModalOpen) {
      const timer = setTimeout(() => {
        navigate("/result");
      }, 1500);
      return () => clearTimeout(timer);
    }
  }, [isCompleted, isGlobalModalOpen, navigate]);

  const renderTipIcon = (iconName: string, className: string) => {
    switch (iconName) {
      case "Hammer":
        return <Hammer className={className} />;
      case "MapPin":
        return <MapPin className={className} />;
      case "AlertTriangle":
        return <AlertTriangle className={className} />;
      case "Shield":
        return <Shield className={className} />;
      case "Megaphone":
        return <Megaphone className={className} />;
      case "Info":
        return <Info className={className} />;
      default:
        return <Lightbulb className={className} />;
    }
  };

  const getColorClass = (color: string) => {
    switch (color) {
      case "rose":
        return "bg-rose-50 text-rose-600 border-rose-100";
      case "blue":
        return "bg-blue-50 text-blue-600 border-blue-100";
      case "amber":
        return "bg-amber-50 text-amber-600 border-amber-100";
      case "emerald":
        return "bg-emerald-50 text-emerald-600 border-emerald-100";
      case "indigo":
        return "bg-indigo-50 text-indigo-600 border-indigo-100";
      case "slate":
        return "bg-slate-50 text-slate-600 border-slate-100";
      default:
        return "bg-blue-50 text-blue-600 border-blue-100";
    }
  };

  const handleTipClick = () => {
    const tip = TIPS[currentTipIndex];
    showTip({
      title: tip.title,
      message: tip.detailContent,
      icon: tip.icon,
      color: tip.color,
      lawClause: tip.lawClause,
      isCompleted,
    });
  };

  const renderStepIcon = () => {
    switch (currentStepIndex) {
      case 0: // 문서 구조 파악 (Scan + Scanning Line Effect)
        return (
          <motion.div
            key="step1"
            initial={{ opacity: 0, scale: 0.8 }}
            animate={{ opacity: 1, scale: 1 }}
            exit={{ opacity: 0, scale: 0.8 }}
            className="absolute z-20 flex flex-col items-center justify-center"
          >
            <div className="relative">
              <Scan
                className="w-20 h-20 text-blue-600 drop-shadow-2xl"
                strokeWidth={2}
              />
              {/* Vertical Scanning Line */}
              <motion.div
                animate={{
                  top: ["10%", "90%", "10%"],
                }}
                transition={{
                  duration: 2,
                  repeat: Infinity,
                  ease: "easeInOut",
                }}
                className="absolute left-0 right-0 h-0.5 bg-blue-400 shadow-[0_0_8px_rgba(96,165,250,0.8)] z-30"
              />
            </div>
          </motion.div>
        );
      case 1: // 위험 조항 스캔 (Search)
        return (
          <motion.div
            key="step2"
            initial={{ opacity: 0, scale: 0.8 }}
            animate={{
              opacity: 1,
              scale: 1,
              x: [-15, 15, -10, 10, 0],
              y: [-10, 10, 10, -10, 0],
            }}
            transition={{
              opacity: { duration: 0.3 },
              x: { duration: 4, repeat: Infinity, ease: "easeInOut" },
              y: { duration: 3, repeat: Infinity, ease: "easeInOut" },
            }}
            className="absolute z-20"
          >
            <Search
              className="w-20 h-20 text-purple-600 drop-shadow-2xl"
              strokeWidth={2}
            />
          </motion.div>
        );
      case 2: // 법률 AI 분석 (BrainCircuit + Pulse + Orbit)
        return (
          <motion.div
            key="step3"
            initial={{ opacity: 0, scale: 0.8 }}
            animate={{ opacity: 1, scale: 1 }}
            exit={{ opacity: 0, scale: 0.8 }}
            className="absolute z-20 flex items-center justify-center"
          >
            <div className="relative">
              <BrainCircuit
                className="w-20 h-20 text-indigo-600 drop-shadow-2xl"
                strokeWidth={2}
              />
              {/* Pulsing ring */}
              <motion.div
                animate={{
                  scale: [1, 1.5, 1],
                  opacity: [0.3, 0, 0.3],
                }}
                transition={{
                  duration: 2,
                  repeat: Infinity,
                  ease: "easeOut",
                }}
                className="absolute inset-0 rounded-full border-2 border-indigo-400"
              />
              {/* Rotating particles */}
              <motion.div
                animate={{ rotate: 360 }}
                transition={{ duration: 8, repeat: Infinity, ease: "linear" }}
                className="absolute inset-[-10px] border border-dashed border-indigo-300/30 rounded-full"
              />
            </div>
          </motion.div>
        );
      case 3: // 분석 마무리 (FileText + Bounce)
        return (
          <motion.div
            key="step4"
            initial={{ opacity: 0, scale: 0.8, y: 20 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            transition={{
              type: "spring",
              stiffness: 260,
              damping: 20,
            }}
            className="absolute z-20"
          >
            <div className="relative">
              <FileText
                className="w-20 h-20 text-slate-600 drop-shadow-2xl"
                strokeWidth={2}
              />
              <motion.div
                animate={{
                  opacity: [0, 1, 0],
                  scale: [0.8, 1.2, 0.8],
                }}
                transition={{
                  duration: 2,
                  repeat: Infinity,
                  ease: "easeInOut",
                }}
                className="absolute -top-2 -right-2 bg-blue-500 w-4 h-4 rounded-full shadow-lg"
              />
            </div>
          </motion.div>
        );
      default: // 보고서 작성 중 (PenTool + Checklist Phase)
        return (
          <motion.div
            key="step5"
            initial={{ opacity: 0, scale: 0.8, y: 10 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.9 }}
            className="absolute z-20 flex items-center justify-center"
          >
            <div className="relative">
              <PenTool
                className="w-20 h-20 text-emerald-600 drop-shadow-2xl"
                strokeWidth={2}
              />
              <motion.div
                animate={{
                  rotate: [-5, 5, -5],
                  x: [-2, 2, -2],
                }}
                transition={{
                  duration: 2,
                  repeat: Infinity,
                  ease: "easeInOut",
                }}
                className="absolute -right-2 -bottom-2 bg-white rounded-full p-1 shadow-md"
              >
                <div className="w-3 h-3 bg-emerald-400 rounded-full animate-pulse" />
              </motion.div>
            </div>
          </motion.div>
        );
    }
  };

  return (
    <div className="h-full w-full relative flex flex-col items-center justify-center overflow-hidden">
      {/* Background Ambience */}
      <div className="absolute inset-0 z-0">
        <div className="absolute top-10 left-10 w-64 h-64 bg-blue-100/40 rounded-full blur-3xl animate-pulse" />
        <div className="absolute bottom-10 right-10 w-80 h-80 bg-indigo-100/40 rounded-full blur-3xl animate-pulse delay-1000" />
      </div>

      <div className="relative z-10 w-full h-full px-6 flex flex-col justify-between items-center py-12">
        {isError ? (
          <AnalysisError
            onHome={() => navigate("/")}
            onRetry={() => analysisQuery.refetch()}
          />
        ) : (
          /* Normal Loading / Completed State */
          <div className="flex-1 w-full flex flex-col items-center justify-center space-y-2">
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
                    transition={{
                      type: "spring",
                      stiffness: 200,
                      damping: 15,
                    }}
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

            {/* 2 & 3. Status Group (Status Text + Checklist) */}
            <div className="flex flex-col items-center w-full space-y-1">
              {/* 2. Main Status Text */}
              <div className="text-center h-auto mb-5">
                <AnimatePresence mode="wait">
                  {analysisStatus === "COMPLETED" ? (
                    <motion.div
                      key="completed"
                      initial={{ opacity: 0, y: 5 }}
                      animate={{ opacity: 1, y: 0 }}
                      exit={{ opacity: 0, y: -5 }}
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
                      initial={{ opacity: 0, y: 5 }}
                      animate={{ opacity: 1, y: 0 }}
                      exit={{ opacity: 0, y: -5 }}
                      transition={{ duration: 0.3 }}
                      className="space-y-1"
                    >
                      <h2 className="text-2xl font-bold text-slate-800 tracking-tight leading-tight">
                        {LOADING_STEPS[currentStepIndex]}
                      </h2>
                      <p className="text-[11px] text-slate-500 font-medium animate-pulse">
                        AI 변호사가 꼼꼼하게 살펴보고 있어요
                      </p>
                    </motion.div>
                  )}
                </AnimatePresence>
              </div>

              {/* 3. Final Loop Rolling Checklist (Only for Step 4) */}
              {currentStepIndex === 4 && (
                <div className="relative w-full flex flex-col items-center justify-start h-auto overflow-visible space-y-2 mt-10">
                  {/* Past Item (Only 1, Grayed out) */}
                  <div className="h-5 flex items-center justify-center">
                    <AnimatePresence mode="popLayout">
                      {currentLoopIndex > 0 && (
                        <motion.div
                          key={`past-${currentLoopIndex - 1}`}
                          initial={{ opacity: 0, y: 3 }}
                          animate={{ opacity: 0.3, y: 0 }}
                          exit={{ opacity: 0, y: -3 }}
                          className="flex items-center space-x-2 grayscale scale-90"
                        >
                          <CheckCircle2 className="w-3 h-3 text-green-500" />
                          <span className="text-[10px] font-semibold text-slate-400 line-through tracking-tight">
                            {FINAL_LOOPS[currentLoopIndex - 1]}
                          </span>
                        </motion.div>
                      )}
                    </AnimatePresence>
                  </div>

                  {/* Current Item */}
                  <div className="relative w-full flex justify-center h-8">
                    <AnimatePresence mode="popLayout" initial={false}>
                      <motion.div
                        key={currentLoopIndex}
                        initial={{ y: 10, opacity: 0, scale: 0.99 }}
                        animate={{ y: 0, opacity: 1, scale: 1 }}
                        exit={{ y: -10, opacity: 0, scale: 0.99 }}
                        transition={{ duration: 0.5, ease: "backOut" }}
                        className="flex items-center space-x-2.5 bg-white border border-slate-200 px-3.5 py-2 rounded-xl shadow-lg shadow-slate-100 absolute top-0 z-20"
                      >
                        <div className="relative w-4 h-4 flex items-center justify-center">
                          <AnimatePresence mode="wait">
                            {isChecked ? (
                              <motion.div
                                key="checked"
                                initial={{ scale: 0 }}
                                animate={{ scale: 1 }}
                                transition={{
                                  type: "spring",
                                  stiffness: 300,
                                  damping: 20,
                                }}
                              >
                                <CheckCircle2 className="w-4 h-4 text-green-500 fill-green-50" />
                              </motion.div>
                            ) : (
                              <motion.div
                                key="loading"
                                initial={{ opacity: 0 }}
                                animate={{ opacity: 1 }}
                                exit={{ opacity: 0 }}
                              >
                                <motion.div
                                  animate={{ rotate: 360 }}
                                  transition={{
                                    duration: 1,
                                    repeat: Infinity,
                                    ease: "linear",
                                  }}
                                >
                                  <Loader2 className="w-4 h-4 text-blue-500" />
                                </motion.div>
                              </motion.div>
                            )}
                          </AnimatePresence>
                        </div>
                        <span
                          className={`text-[13px] font-semibold transition-colors duration-300 whitespace-pre-line text-left leading-tight ${isChecked ? "text-slate-800" : "text-slate-600"}`}
                        >
                          {FINAL_LOOPS[currentLoopIndex]}
                        </span>
                      </motion.div>
                    </AnimatePresence>
                  </div>

                  {/* Next Item Hint (Grayed out) */}
                  <div className="h-5 flex items-center justify-center">
                    <AnimatePresence mode="popLayout">
                      {currentLoopIndex < FINAL_LOOPS.length - 1 && (
                        <motion.div
                          key={`next-${currentLoopIndex + 1}`}
                          initial={{ opacity: 0, y: 3 }}
                          animate={{ opacity: 0.3, y: 0 }}
                          exit={{ opacity: 0, y: -3 }}
                          className="flex items-center space-x-2 grayscale scale-90"
                        >
                          <div className="w-3 h-3 rounded-full border-2 border-slate-300 border-dashed" />
                          <span className="text-[10px] font-semibold text-slate-400 tracking-tight">
                            {FINAL_LOOPS[currentLoopIndex + 1]}
                          </span>
                        </motion.div>
                      )}
                    </AnimatePresence>
                  </div>
                </div>
              )}
            </div>
          </div>
        )}

        {/* 3. Notification Permission Guide & Background Guide (Step 1 Addition) */}
        {!isCompleted && !isError && Notification.permission !== "granted" && (
          <motion.div
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            className="w-full max-w-sm px-4 mb-4"
          >
            <div className="bg-blue-50/50 backdrop-blur-sm border border-blue-100 rounded-2xl p-4 flex items-center space-x-4 shadow-sm">
              <div className="bg-blue-100 p-2 rounded-xl">
                <Megaphone className="w-5 h-5 text-blue-600" />
              </div>
              <div className="flex-1">
                <p className="text-xs font-bold text-slate-800 leading-snug">
                  알림을 허용하고 분석 결과를 받아보세요
                </p>
                <p className="text-[10px] text-slate-500 font-medium mt-0.5">
                  브라우저 상단 알림 허용을 클릭해 주세요.
                </p>
              </div>
              <button
                onClick={() => Notification.requestPermission()}
                className="px-3 py-1.5 bg-blue-600 text-white text-[10px] font-bold rounded-lg shadow-sm hover:bg-blue-700 transition-colors"
              >
                권한 요청
              </button>
            </div>
          </motion.div>
        )}

        {/* 4. Rotating Legal Tips (Improved UI) */}
        <div className="w-full max-w-sm pb-6">
          <div className="flex items-center justify-between mb-3 px-1">
            <div className="flex items-center space-x-2">
              <div className="bg-amber-100 p-1 rounded-lg">
                <Lightbulb className="w-4 h-4 text-amber-600" />
              </div>
              <span className="text-xs font-black text-slate-800 uppercase tracking-widest">
                한 줄 법률 팁
              </span>
            </div>
            <div className="flex space-x-1">
              {TIPS.map((_, idx) => (
                <div
                  key={idx}
                  onClick={() => setCurrentTipIndex(idx)}
                  className={`h-1.5 rounded-full transition-all duration-300 cursor-pointer hover:bg-slate-400 ${
                    idx === currentTipIndex
                      ? "w-4 bg-slate-800"
                      : "w-1.5 bg-slate-100"
                  }`}
                />
              ))}
            </div>
          </div>

          <div
            onClick={handleTipClick}
            className="relative h-44 bg-white border-2 border-slate-100 rounded-[2rem] shadow-xl shadow-slate-200/50 overflow-hidden group cursor-pointer active:scale-[0.98] transition-all hover:border-blue-200"
          >
            <AnimatePresence mode="wait">
              <motion.div
                key={currentTipIndex}
                initial={{ opacity: 0, x: 20 }}
                animate={{ opacity: 1, x: 0 }}
                exit={{ opacity: 0, x: -20 }}
                transition={{ type: "spring", stiffness: 300, damping: 30 }}
                className="absolute inset-0 p-6 flex flex-col justify-center"
              >
                <div className="flex items-start space-x-4">
                  <div
                    className={`p-3 rounded-2xl border ${getColorClass(TIPS[currentTipIndex].color)}`}
                  >
                    {renderTipIcon(TIPS[currentTipIndex].icon, "w-6 h-6")}
                  </div>
                  <div className="flex-1 pt-0.5">
                    <h4 className="text-lg font-bold text-slate-900 mb-2 break-keep">
                      {TIPS[currentTipIndex].title}
                    </h4>
                    <p className="text-sm text-slate-600 font-medium leading-relaxed break-keep whitespace-pre-line">
                      {TIPS[currentTipIndex].content}
                    </p>
                  </div>
                </div>

                <div className="absolute top-5 right-7 flex items-center space-x-1.5 bg-slate-50 px-2.5 py-1.5 rounded-full border border-slate-100 shadow-sm transition-transform active:scale-90">
                  <span className="text-[10px] font-black text-slate-500 tracking-tighter">
                    클릭하여 자세히 보기
                  </span>
                  <div className="relative w-1.5 h-1.5">
                    <div className="absolute inset-0 rounded-full bg-blue-500 animate-ping opacity-75" />
                    <div className="relative rounded-full w-1.5 h-1.5 bg-blue-600" />
                  </div>
                </div>
              </motion.div>
            </AnimatePresence>
          </div>
        </div>
      </div>
    </div>
  );
};

export default AnalysisLoading;
