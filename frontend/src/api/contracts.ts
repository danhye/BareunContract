import axios from "axios";
import type { ContractUploadResponse } from "../types/api";

const API_BASE_URL = "/api";

export const uploadContract = async (
  file: File,
): Promise<ContractUploadResponse> => {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("filename", file.name);

  const response = await axios.post<ContractUploadResponse>(
    `${API_BASE_URL}/contracts/upload`,
    formData,
    {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    },
  );

  return response.data;
};
