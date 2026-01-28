export interface ContractUploadResponse {
  contractId: string;
  accessToken: string;
  originalFileName: string;
  uploadedAt: string;
}

export interface ApiError {
  errorCode: string;
  message: string;
  path: string;
  timestamp: string;
}
