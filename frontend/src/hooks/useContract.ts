import { useNavigate } from "react-router-dom";
import { useStore } from "../store/useStore";
import { useModalStore } from "../store/useModalStore";
import { uploadContract } from "../api/contracts";
import { useApiError } from "./useApiError";

export const useContract = () => {
  const navigate = useNavigate();
  const { file, setFile, setContractId, setAccessToken } = useStore();
  const { showAlert } = useModalStore();
  const { handleError } = useApiError();

  const validateFile = (file: File) => {
    const fileName = file.name.toLowerCase();
    if (file.type !== "application/pdf" && !fileName.endsWith(".pdf")) {
      showAlert({
        title: "형식 오류",
        message: "PDF 형식의 파일만 업로드 가능합니다.",
      });
      return false;
    }
    return true;
  };

  const validateSize = (file: File) => {
    const MAX_SIZE = 50 * 1024 * 1024; // 50MB
    if (file.size > MAX_SIZE) {
      showAlert({
        title: "용량 초과",
        message: "파일 용량이 너무 큽니다.\n최대 50MB까지 업로드 가능합니다.",
      });
      return false;
    }
    return true;
  };

  const handleFileSelect = (selectedFile: File) => {
    if (!validateFile(selectedFile)) return;

    setFile(selectedFile);
    setTimeout(() => {
      navigate("/preview");
    }, 500);
  };

  const handleUpload = async () => {
    if (!file) {
      showAlert({ message: "파일이 존재하지 않습니다." });
      return;
    }

    if (!validateSize(file)) return;

    try {
      // 분석 로딩 페이지로 먼저 이동
      navigate("/analysis-loading");

      // API 요청
      const response = await uploadContract(file);

      // 성공 시 스토어에 저장
      setContractId(response.contractId);
      setAccessToken(response.accessToken);

      console.log("Upload Success:", response);
    } catch (error) {
      console.error("Upload Failed:", error);
      handleError(error);
      navigate("/"); // 실패 시 홈으로 복귀
    }
  };

  return {
    file,
    handleFileSelect,
    handleUpload,
  };
};
