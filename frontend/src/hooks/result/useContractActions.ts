import { useState } from "react";
import { downloadHighlightedReport, downloadReport } from "../../api/contracts";

interface UseContractActionsProps {
    contractId: string | null;
    accessToken: string | null;
    handleError: (error: unknown) => void;
}

export const useContractActions = ({
    contractId,
    accessToken,
    handleError,
}: UseContractActionsProps) => {
    const [isDownloading, setIsDownloading] = useState(false);
    const [isDownloadingHighlight, setIsDownloadingHighlight] = useState(false);

    const downloadPDF = async () => {
        if (!contractId || !accessToken || isDownloading) return;
        setIsDownloading(true);

        try {
            const blob = await downloadReport(contractId, accessToken);
            const url = window.URL.createObjectURL(blob);
            const a = document.createElement("a");
            a.href = url;
            a.download = `AI_계약_분석_리포트_${new Date().toLocaleDateString()}.pdf`;
            document.body.appendChild(a);
            a.click();
            window.URL.revokeObjectURL(url);
            document.body.removeChild(a);
        } catch (error) {
            handleError(error);
        } finally {
            setIsDownloading(false);
        }
    };

    const downloadHighlightedPDF = async () => {
        if (!contractId || !accessToken || isDownloadingHighlight) return;
        setIsDownloadingHighlight(true);

        try {
            const blob = await downloadHighlightedReport(contractId, accessToken);
            const url = window.URL.createObjectURL(blob);
            const a = document.createElement("a");
            a.href = url;
            a.download = `highlighted_contract_${new Date().toLocaleDateString()}.pdf`;
            document.body.appendChild(a);
            a.click();
            window.URL.revokeObjectURL(url);
            document.body.removeChild(a);
        } catch (error) {
            handleError(error);
        } finally {
            setIsDownloadingHighlight(false);
        }
    };

    return {
        isDownloading,
        isDownloadingHighlight,
        downloadPDF,
        downloadHighlightedPDF,
    };
};
