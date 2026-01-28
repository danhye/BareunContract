import { Outlet, useLocation, useNavigate } from "react-router-dom";
import Header from "../components/common/Header";

const MobileLayout = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const isHome = location.pathname === "/";
  const isResult = location.pathname === "/result";

  const getTitle = () => {
    switch (location.pathname) {
      case "/result":
        return "AI 분석 리포트";
      default:
        return "";
    }
  };

  return (
    // Outer Container: Lock scroll
    <div className="h-screen w-screen overflow-hidden bg-gray-100 flex items-center justify-center">
      {/* Mobile Frame: Fixed size or full height, overflow handled inside */}
      <div className="w-full h-full max-w-md bg-slate-50 flex flex-col shadow-2xl relative overflow-hidden">
        {/* Header */}
        <Header
          isHomeHeader={isHome}
          title={getTitle()}
          showBackButton={!isHome && !isResult}
          showHomeButton={!isHome}
          onBack={() => navigate(-1)}
        />

        {/* Main Content: Layout Shell */}
        {/* Each page (Home, Chat, etc.) must handle its own scrolling */}
        <main className="flex-1 overflow-hidden relative flex flex-col bg-slate-50">
          <Outlet />
        </main>
      </div>
    </div>
  );
};

export default MobileLayout;
