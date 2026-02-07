import { useState, useEffect } from "react";
import { useContractQueries } from "./useContractQueries";
import { ANALYSIS_CHECKLIST } from "../constants/analysis";

interface UseAnalysisProgressProps {
  contractId: string | null;
  accessToken: string | null;
  isCompleted: boolean;
}

export const useAnalysisProgress = ({
  contractId,
  accessToken,
  isCompleted,
}: UseAnalysisProgressProps) => {
  const [currentStepIndex, setCurrentStepIndex] = useState(0);
  const [currentSseStage, setCurrentSseStage] = useState<
    "text-extraction" | "category-scan" | "toxic-analysis" | "report-generation"
  >("text-extraction");

  const [currentLoopIndex, setCurrentLoopIndex] = useState(0);
  const [isChecked, setIsChecked] = useState(false);

  const { progressData } = useContractQueries(contractId, accessToken, {
    enableSSE: true,
    stage: currentSseStage,
  });

  // SSE Step Transition Logic
  useEffect(() => {
    if (progressData) {
      if (progressData.status === "DONE") {
        if (
          progressData.step === "TEXT_EXTRACTION" ||
          progressData.step === "TEXT_EXTRACTING"
        ) {
          setCurrentStepIndex(1);
          setCurrentSseStage("category-scan");
        } else if (
          progressData.step === "CATEGORY_SCAN" ||
          progressData.step === "CATEGORY_SCANNING"
        ) {
          setCurrentStepIndex(2);
          setCurrentSseStage("toxic-analysis");
        } else if (
          progressData.step === "TOXIC_ANALYSIS" ||
          progressData.step === "TOXIC_ANALYZING"
        ) {
          setCurrentStepIndex(3);
          setCurrentSseStage("report-generation");
        } else if (
          progressData.step === "REPORT_GENERATION" ||
          progressData.step === "REPORT_GENERATING"
        ) {
          setCurrentStepIndex(4);
        }
      } else if (progressData.status === "IN_PROGRESS") {
        if (
          (progressData.step === "CATEGORY_SCAN" ||
            progressData.step === "CATEGORY_SCANNING") &&
          currentStepIndex < 1
        ) {
          setCurrentStepIndex(1);
          setCurrentSseStage("category-scan");
        } else if (
          (progressData.step === "TOXIC_ANALYSIS" ||
            progressData.step === "TOXIC_ANALYZING") &&
          currentStepIndex < 2
        ) {
          setCurrentStepIndex(2);
          setCurrentSseStage("toxic-analysis");
        } else if (
          (progressData.step === "REPORT_GENERATION" ||
            progressData.step === "REPORT_GENERATING") &&
          currentStepIndex < 3
        ) {
          setCurrentStepIndex(3);
          setCurrentSseStage("report-generation");
        }
      }
    }
  }, [progressData, currentStepIndex]);

  // Fallback Logic
  useEffect(() => {
    if (isCompleted && currentStepIndex < 4) {
      setCurrentStepIndex(4);
    }
  }, [isCompleted, currentStepIndex]);

  // Reset checklist when entering a step that uses it
  useEffect(() => {
    if (currentStepIndex === 1 || currentStepIndex === 2) {
      setCurrentLoopIndex(0);
      setIsChecked(false);
    }
  }, [currentStepIndex]);

  // Checklist Loop Logic
  useEffect(() => {
    const isLoopingStep = currentStepIndex === 1 || currentStepIndex === 2;
    if (!isLoopingStep) return;

    if (isChecked) {
      const timer = setTimeout(() => {
        setIsChecked(false);
        setCurrentLoopIndex((prev) => (prev + 1) % ANALYSIS_CHECKLIST.length);
      }, 1500);
      return () => clearTimeout(timer);
    } else {
      const timer = setTimeout(() => {
        setIsChecked(true);
      }, 2000);
      return () => clearTimeout(timer);
    }
  }, [isChecked, currentLoopIndex, currentStepIndex]);

  return {
    currentStepIndex,
    setCurrentStepIndex,
    currentSseStage,
    currentLoopIndex,
    isChecked,
    progressData,
  };
};
