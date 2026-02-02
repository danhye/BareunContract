import axios from "axios";
import type {
  ApiResponse,
  ContractReportResponse,
  ContractUploadResponse,
} from "../types/api";

const API_BASE_URL = "/api";

export const uploadContract = async (
  file: File,
): Promise<ContractUploadResponse> => {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("name", file.name);

  const response = await axios.post<ApiResponse<ContractUploadResponse>>(
    `${API_BASE_URL}/contracts/upload`,
    formData,
    {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    },
  );

  return response.data.data;
};

export const downloadReport = async (
  contractId: string,
  accessToken: string,
): Promise<Blob> => {
  const response = await axios.get(
    `${API_BASE_URL}/contracts/${contractId}/download/report`,
    {
      headers: {
        "X-ACCESS-TOKEN": accessToken,
      },
      responseType: "blob",
    },
  );

  return response.data;
};

export const downloadHighlightedReport = async (
  contractId: string,
  accessToken: string,
): Promise<Blob> => {
  const response = await axios.get(
    `${API_BASE_URL}/contracts/${contractId}/download/highlight`,
    {
      headers: {
        "X-ACCESS-TOKEN": accessToken,
      },
      responseType: "blob",
    },
  );

  return response.data;
};

export const getContractReport = async (
  contractId: string,
  accessToken: string,
): Promise<ContractReportResponse> => {
  const response = await axios.get<ApiResponse<ContractReportResponse>>(
    `${API_BASE_URL}/contracts/${contractId}/report`,
    {
      headers: {
        "X-ACCESS-TOKEN": accessToken,
      },
    },
  );

  return response.data.data;
};
