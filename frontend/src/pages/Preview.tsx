import { useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";
import { Document, Page, pdfjs } from "react-pdf";
import { ChevronRight, Check, FileText, ChevronLeft } from "lucide-react";
import { useContract } from "../hooks/useContract";
import { motion, AnimatePresence } from "framer-motion";
import DocumentSkeleton from "../components/common/DocumentSkeleton";
import "react-pdf/dist/Page/AnnotationLayer.css";
import "react-pdf/dist/Page/TextLayer.css";

// Set worker correctly for Vite
pdfjs.GlobalWorkerOptions.workerSrc = `//unpkg.com/pdfjs-dist@${pdfjs.version}/build/pdf.worker.min.mjs`;

const Preview = () => {
  const { file, handleUpload } = useContract();
  const navigate = useNavigate();
  const [numPages, setNumPages] = useState<number>(0);
  const [pageNumber, setPageNumber] = useState<number>(1);
  const [containerWidth, setContainerWidth] = useState<number>(0);
  const [containerHeight, setContainerHeight] = useState<number>(0);
  const [isPageRendered, setIsPageRendered] = useState(false);

  useEffect(() => {
    if (!file) {
      navigate("/");
    }
  }, [file, navigate]);

  function onDocumentLoadSuccess({ numPages }: { numPages: number }) {
    setNumPages(numPages);
  }

  const handleNext = () => {
    if (pageNumber < numPages) {
      setPageNumber((prev) => prev + 1);
    }
  };

  const handlePrev = () => {
    if (pageNumber > 1) {
      setPageNumber((prev) => prev - 1);
    }
  };

  const startAnalysis = async () => {
    await handleUpload();
  };

  // Calculate dimensions to fit within container
  const paddingX = 32;
  const paddingY = 160;
  const availableWidth = containerWidth ? containerWidth - paddingX : 300;
  const availableHeight = containerHeight ? containerHeight - paddingY : 500;

  // A4 ratio (1 : 1.414)
  const a4Ratio = 1 / 1.414;

  // Calculate based on height first
  let finalHeight = availableHeight;
  let finalWidth = availableHeight * a4Ratio;

  // If height-based width is too wide, scale down based on width instead
  if (finalWidth > availableWidth) {
    finalWidth = availableWidth;
    finalHeight = availableWidth / a4Ratio;
  }

  return (
    <div className="h-full relative flex flex-col overflow-hidden">
      {/* PDF Viewer Area */}
      <div
        className="flex-1 overflow-auto scrollbar-hide flex items-center justify-center pt-4 pb-32 px-4"
        ref={(el) => {
          if (el) {
            if (el.clientWidth !== containerWidth) setContainerWidth(el.clientWidth);
            if (el.clientHeight !== containerHeight) setContainerHeight(el.clientHeight);
          }
        }}
      >
        {file ? (
          <div
            className="relative shadow-xl rounded-xl overflow-hidden border border-slate-200 bg-white"
            style={{
              width: finalWidth,
              height: finalHeight,
            }}
          >
            <AnimatePresence>
              {!isPageRendered && (
                <motion.div
                  key="skeleton"
                  initial={{ opacity: 1 }}
                  exit={{ opacity: 0 }}
                  transition={{ duration: 0.3 }}
                  className="absolute inset-0 z-10"
                >
                  <DocumentSkeleton width={finalWidth} />
                </motion.div>
              )}
            </AnimatePresence>

            <motion.div
              animate={{ opacity: isPageRendered ? 1 : 0 }}
              transition={{ duration: 0.4 }}
              className={isPageRendered ? "relative z-0" : "absolute inset-0 invisible"}
            >
              <Document
                file={file}
                onLoadSuccess={onDocumentLoadSuccess}
                loading={null}
                error={
                  <div className="flex flex-col items-center justify-center p-8 text-red-500 text-center">
                    <FileText className="w-8 h-8 mb-2 opacity-50" />
                    <span>PDF를 불러올 수 없습니다.</span>
                  </div>
                }
              >
                <Page
                  pageNumber={pageNumber}
                  width={finalWidth}
                  onRenderSuccess={() => setIsPageRendered(true)}
                  renderTextLayer={false}
                  renderAnnotationLayer={false}
                  loading={null}
                />
              </Document>
            </motion.div>
          </div>
        ) : (
          <div className="flex flex-col items-center justify-center h-full text-slate-400">
            <FileText className="w-12 h-12 mb-2 opacity-20" />
            <p>파일이 없습니다.</p>
          </div>
        )}
      </div>

      {/* Bottom Controls Layer - Absolute position within mobile frame */}
      <div className="absolute bottom-0 left-0 right-0 z-50 pointer-events-none">
        {/* Page Controls - Floating above button */}
        <div className="flex justify-center mb-4 pointer-events-auto">
          <div className="flex items-center bg-white/90 backdrop-blur-md px-4 py-2 rounded-full shadow-lg border border-slate-200 space-x-4">
            <button
              onClick={handlePrev}
              disabled={pageNumber <= 1}
              className="p-2 text-slate-600 disabled:opacity-30 hover:bg-slate-100 rounded-full transition-colors"
            >
              <ChevronLeft className="w-6 h-6" />
            </button>
            <span className="text-sm font-semibold font-mono text-slate-700">
              {pageNumber} / {numPages || "-"}
            </span>
            <button
              onClick={handleNext}
              disabled={pageNumber >= numPages}
              className="p-2 text-slate-600 disabled:opacity-30 hover:bg-slate-100 rounded-full transition-colors"
            >
              <ChevronRight className="w-6 h-6" />
            </button>
          </div>
        </div>

        {/* Action Button - Fixed at bottom of the frame */}
        <div className="bg-white border-t border-slate-200 p-4 shadow-[0_-4px_6px_-1px_rgba(0,0,0,0.1)] pointer-events-auto">
          <button
            onClick={startAnalysis}
            className="w-full bg-blue-600 hover:bg-blue-700 active:bg-blue-800 text-white text-lg font-bold py-4 rounded-2xl shadow-lg shadow-blue-500/30 flex items-center justify-center space-x-2 transition-all transform active:scale-[0.98]"
          >
            <span>이대로 분석하기</span>
            <Check className="w-5 h-5" />
          </button>
        </div>
      </div>
    </div>
  );
};

export default Preview;
