import { Outlet, useLocation, useNavigate } from "react-router-dom";
import Header from "../components/common/Header";
import { motion, AnimatePresence } from "framer-motion";
import StepIndicator from "../components/common/StepIndicator";
import RiskDetailDrawer from "../components/RiskDetailDrawer";

const MobileLayout = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const isHome = location.pathname === "/";
  const isResult = location.pathname === "/result";
  const isAnalysisLoading = location.pathname === "/analysis-loading";

  // Step Calculation
  const getStepInfo = () => {
    switch (location.pathname) {
      case "/":
        return 1;
      case "/preview":
        return 2;
      case "/analysis-loading":
        return 3;
      case "/result":
        return 4;
      case "/complete":
        return 5;
      default:
        return 0;
    }
  };

  const currentStep = getStepInfo();

  const getTitle = () => {
    switch (location.pathname) {
      case "/result":
        return "AI 분석 리포트";
      case "/preview":
        return "계약서 미리보기";
      case "/complete":
        return "분석 완료";
      case "/analysis-loading":
        return "계약서 분석 중";
      default:
        return "";
    }
  };

  return (
    // Outer Container: Lock scroll
    <div className="h-screen w-screen overflow-hidden bg-gray-100 flex items-center justify-center">
      {/* Mobile Frame: Fixed size or full height, overflow handled inside */}
      <div className="w-full h-full max-w-md bg-slate-50 flex flex-col shadow-2xl relative overflow-hidden">
        {/* Header - Shown on all pages except complete, logic adjusted for buttons */}
        {location.pathname !== "/complete" && (
          <Header
            isHomeHeader={isHome}
            title={getTitle()}
            showBackButton={!isHome && !isResult && !isAnalysisLoading}
            showHomeButton={!isHome && !isAnalysisLoading}
            onBack={() => navigate(-1)}
          />
        )}

        {/* Step Indicator - Show only if step is valid and NOT on preview page */}
        {currentStep > 0 && location.pathname !== "/preview" && (
          <StepIndicator
            currentStep={currentStep}
            totalSteps={5}
            labels={["등록", "확인", "분석", "결과", "완료"]}
          />
        )}

        {/* Main Content: Layout Shell */}
        <main className="flex-1 overflow-hidden relative bg-slate-50">
          <AnimatePresence>
            <motion.div
              key={location.pathname}
              initial={{ opacity: location.pathname === "/result" ? 1 : 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{
                duration: location.pathname === "/result" ? 0 : 0.25,
                ease: "easeInOut",
              }}
              className="absolute inset-0 flex flex-col min-h-0 overflow-hidden"
            >
              <Outlet />
            </motion.div>
          </AnimatePresence>
        </main>

        {/* Global UI Elements within Mobile Frame */}
        <RiskDetailDrawer />
      </div>
    </div>
  );
};

export default MobileLayout;
