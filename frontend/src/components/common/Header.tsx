import { useNavigate } from "react-router-dom";
import { ChevronLeft, Home } from "lucide-react";
import { cn } from "../../lib/utils";

interface HeaderProps {
  title?: string;
  showBackButton?: boolean;
  onBack?: () => void;
  showHomeButton?: boolean;
  leftElement?: React.ReactNode;
  rightElement?: React.ReactNode;
  isHomeHeader?: boolean;
  className?: string;
}

const Header = ({
  title,
  showBackButton = false,
  onBack,
  showHomeButton = false,
  leftElement,
  rightElement,
  isHomeHeader = false,
  className,
}: HeaderProps) => {
  const navigate = useNavigate();

  const handleBack = () => {
    if (onBack) {
      onBack();
    } else {
      navigate(-1);
    }
  };

  return (
    <header
      className={cn(
        "bg-white/80 backdrop-blur-md p-3 px-5 sticky top-0 z-50 border-b border-slate-100 flex justify-between items-center safe-area-top flex-none min-h-[64px]",
        className,
      )}
    >
      {isHomeHeader ? (
        <h1 className="text-2xl font-bold bg-gradient-to-r from-blue-700 to-indigo-600 bg-clip-text text-transparent">
          바른계약
        </h1>
      ) : (
        <div className="flex items-center w-full relative justify-center">
          {/* Left Section */}
          <div className="absolute left-0 flex items-center">
            {showBackButton && (
              <button
                onClick={handleBack}
                className="p-2 text-slate-600 hover:bg-slate-100 rounded-full transition-colors -ml-2"
              >
                <ChevronLeft className="w-6 h-6" />
              </button>
            )}
            {leftElement}
          </div>

          {/* Center Section */}
          <h1 className="text-lg font-bold text-slate-800 truncate px-10">
            {title}
          </h1>

          {/* Right Section */}
          <div className="absolute right-0 flex items-center">
            {rightElement}
            {showHomeButton && (
              <button
                onClick={() => navigate("/")}
                className="p-2 text-slate-600 hover:bg-slate-100 rounded-full transition-colors -mr-2"
              >
                <Home className="w-6 h-6" />
              </button>
            )}
          </div>
        </div>
      )}
    </header>
  );
};

export default Header;
