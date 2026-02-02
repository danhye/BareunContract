import { Outlet, useLocation, useNavigate } from "react-router-dom";
import Header from "../components/common/Header";
import { motion, AnimatePresence } from "framer-motion";

const MobileLayout = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const isHome = location.pathname === "/";
  const isResult = location.pathname === "/result";
  const isAnalysisLoading = location.pathname === "/analysis-loading";

  const getTitle = () => {
    switch (location.pathname) {
      case "/result":
        return "AI 분석 리포트";
      case "/preview":
        return "계약서 미리보기";
      default:
        return "";
    }
  };

  return (
    // Outer Container: Lock scroll
    <div className="h-screen w-screen overflow-hidden bg-gray-100 flex items-center justify-center">
      {/* Mobile Frame: Fixed size or full height, overflow handled inside */}
      <div className="w-full h-full max-w-md bg-slate-50 flex flex-col shadow-2xl relative overflow-hidden">
        {/* Header - Hidden only on loading page if needed, but keeping for consistency */}
        {!isAnalysisLoading && (
          <Header
            isHomeHeader={isHome}
            title={getTitle()}
            showBackButton={!isHome && !isResult}
            showHomeButton={!isHome}
            onBack={() => navigate(-1)}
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
      </div>
    </div>
  );
};

export default MobileLayout;
