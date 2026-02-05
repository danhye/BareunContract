import React, { useRef, useState, useEffect } from "react";
import { ShieldCheck, Brain, FileText, CheckCircle } from "lucide-react";
import { useNavigate } from "react-router-dom";
import { useContract } from "../hooks/useContract";
import { useStore } from "../store/useStore";
import { cn } from "../lib/utils";

const Home = () => {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const navigate = useNavigate();

  // [검증용] 이전 분석 취소 결과 확인 로그
  useEffect(() => {
    const lastCancel = localStorage.getItem("LAST_CANCEL_SUCCESS");
    if (lastCancel) {
      console.log(
        "%c🛡️ [시스템] 이전 분석 취소 기록 발견!",
        "color: white; background: #2563eb; padding: 4px 8px; border-radius: 4px; font-weight: bold;",
      );
      console.log(`📍 결과: ${lastCancel}`);
      // 확인 후 삭제 (원하시면 주석 처리하여 유지 가능)
      // localStorage.removeItem("LAST_CANCEL_SUCCESS");
    }
  }, []);
  const { file, handleFileSelect } = useContract();
  const { resetAnalysisData } = useStore();
  const [isDragging, setIsDragging] = useState(false);

  // 컴포넌트 마운트 시 이전 분석 데이터 초기화
  useEffect(() => {
    resetAnalysisData();
  }, [resetAnalysisData]);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    if (e.target.files && e.target.files[0]) {
      handleFileSelect(e.target.files[0]);
    }
  };

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    setIsDragging(false);
    if (e.dataTransfer.files && e.dataTransfer.files[0]) {
      handleFileSelect(e.dataTransfer.files[0]);
    }
  };

  return (
    <div className="h-full overflow-y-auto w-full p-6 relative scroll-smooth space-y-8 scrollbar-hide">
      {/* Hero Section */}
      <section className="space-y-4">
        <div className="inline-flex items-center space-x-2 bg-gradient-to-r from-blue-600 to-indigo-600 text-white px-4 py-1.5 rounded-full text-xs font-bold shadow-lg shadow-blue-600/20 animate-in fade-in slide-in-from-left duration-700">
          <ShieldCheck className="w-3.5 h-3.5" />
          <span className="tracking-tight">안심 창업 파트너</span>
        </div>
        <h2 className="text-3xl font-heading font-bold leading-tight text-slate-800">
          복잡한 계약서는 맡기고, <br />
          <span className="text-blue-600">안심하고 창업</span>하세요.
        </h2>
        <p className="text-lg text-slate-600 leading-relaxed">
          어려운 프랜차이즈 계약서,
          <br />
          전문가처럼 꼼꼼하게 분석해드립니다.
        </p>
      </section>

      {/* Upload Card */}
      <section>
        {file ? (
          <div className="bg-white rounded-3xl border border-slate-200 p-6 shadow-lg text-center animate-in fade-in zoom-in duration-300">
            <div className="bg-green-100 p-6 rounded-full inline-flex mb-4">
              <ShieldCheck className="w-10 h-10 text-green-600" />
            </div>
            <h3 className="text-xl font-bold text-slate-900 mb-1">
              파일이 준비되었습니다
            </h3>
            <p className="text-slate-500 text-sm mb-6 max-w-[200px] mx-auto truncate font-medium bg-slate-100 px-3 py-1 rounded-full">
              {file.name}
            </p>

            <div className="grid gap-3">
              <button
                onClick={() => navigate("/preview")}
                className="w-full bg-blue-600 text-white px-6 py-4 rounded-xl font-button font-bold shadow-lg shadow-blue-900/20 hover:bg-blue-700 transition-colors"
              >
                미리보기로 이동
              </button>
              <button
                onClick={() => fileInputRef.current?.click()}
                className="w-full bg-white text-slate-500 border border-slate-200 px-6 py-3 rounded-xl font-button font-bold hover:bg-slate-50 transition-colors"
              >
                다른 파일 선택하기
              </button>
            </div>

            <input
              type="file"
              ref={fileInputRef}
              className="hidden"
              accept=".pdf,image/*"
              onChange={handleFileChange}
            />
          </div>
        ) : (
          <div
            onClick={() => fileInputRef.current?.click()}
            onDragOver={(e) => {
              e.preventDefault();
              setIsDragging(true);
            }}
            onDragLeave={() => setIsDragging(false)}
            onDrop={handleDrop}
            className={cn(
              "relative group cursor-pointer overflow-hidden rounded-3xl border-2 border-dashed transition-all duration-300 flex flex-col items-center justify-center py-12 px-6 text-center bg-white shadow-lg",
              isDragging
                ? "border-blue-500 bg-blue-50 scale-[1.02]"
                : "border-slate-300 hover:border-blue-400 hover:bg-slate-50",
            )}
          >
            <div className="bg-blue-100 p-6 rounded-full mb-6 group-hover:scale-110 transition-transform duration-300">
              <FileText className="w-10 h-10 text-blue-600" />
            </div>
            <h3 className="text-xl font-bold text-slate-900 mb-2">
              분석할 계약서 선택
            </h3>
            <p className="text-slate-500 text-sm leading-relaxed">
              PDF 형식의 파일을 여기에 <br />
              끌어다 놓거나 클릭해서 업로드하세요
            </p>
            <div className="mt-6 bg-slate-900 text-white px-8 py-3 rounded-xl font-button font-bold shadow-lg shadow-blue-900/20 group-hover:bg-blue-600 transition-all duration-300">
              파일 선택하기
            </div>
            <input
              type="file"
              ref={fileInputRef}
              className="hidden"
              accept=".pdf, application/pdf"
              onChange={handleFileChange}
            />
          </div>
        )}
      </section>

      {/* Features Grid */}
      <section className="space-y-4 pb-6">
        <h3 className="text-lg font-bold text-slate-800 px-1">
          안심 계약 솔루션
        </h3>
        <div className="grid gap-4">
          {/* Feature 1 */}
          <div className="bg-white rounded-2xl p-5 border border-slate-100 shadow-sm flex items-start space-x-4">
            <div className="bg-blue-50 p-3 rounded-xl flex-shrink-0">
              <Brain className="w-6 h-6 text-blue-600" />
            </div>
            <div>
              <h4 className="font-bold text-slate-900 mb-1">AI 스마트 분석</h4>
              <p className="text-sm text-slate-600 leading-snug break-keep">
                복잡한 계약서, AI가 빠짐없이 분석하여 위험을 알려드려요.
              </p>
            </div>
          </div>

          {/* Feature 2 */}
          <div className="bg-white rounded-2xl p-5 border border-slate-100 shadow-sm flex items-start space-x-4">
            <div className="bg-green-50 p-3 rounded-xl flex-shrink-0">
              <FileText className="w-6 h-6 text-green-600" />
            </div>
            <div>
              <h4 className="font-bold text-slate-900 mb-1">안심 리포트</h4>
              <p className="text-sm text-slate-600 leading-snug break-keep">
                위험 요소를 한눈에 파악하는 리포트를 제공해요.
              </p>
            </div>
          </div>

          {/* Feature 3 */}
          <div className="bg-white rounded-2xl p-5 border border-slate-100 shadow-sm flex items-start space-x-4">
            <div className="bg-purple-50 p-3 rounded-xl flex-shrink-0">
              <CheckCircle className="w-6 h-6 text-purple-600" />
            </div>
            <div>
              <h4 className="font-bold text-slate-900 mb-1">필수 가이드</h4>
              <p className="text-sm text-slate-600 leading-snug break-keep">
                놓치기 쉬운 계약 필수 항목, 체크리스트로 확인하세요.
              </p>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
};

export default Home;
