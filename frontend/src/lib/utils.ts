import { type ClassValue, clsx } from "clsx";
import { twMerge } from "tailwind-merge";

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}

export function formatAnalysisText(text: string): string {
  if (!text) return "";

  // 1. 번호 및 주요 키워드 앞 줄바꿈 (특히, 추가)
  let formatted = text
    .trim()
    .replace(/([①-⑳]|\d+\.(?=[^0-9])|다만,|단,|따라서,|특히,)/g, "\n$1");

  // 2. 문장 끝 줄바꿈 - 법률 용어 약어(원. 부재료 등) 오작동 방지
  // 2글자 이상의 한글 뒤 마침표와 공백이 있고, 그 뒤에 새로운 내용이 올 때만 분리
  formatted = formatted.replace(/([가-힣]{2,}\.)\s+(?=[가-힣①-⑳\d])/g, "$1\n");

  // 3. 계층형 스타일 및 시각적 들여쓰기 적용
  let indentSize = ""; // 기본 들여쓰기
  return formatted
    .split("\n")
    .map((line) => line.trim())
    .filter((line) => line.length > 0)
    .map((line) => {
      // Level 1: ① 형태 (최상위)
      if (/^[①-⑳]/.test(line)) {
        indentSize = "    "; // 이 번호에 속한 다음 문장들의 들여쓰기
        return line;
      }
      // Level 2: 1. 형태 (중간)
      if (/^\d+\./.test(line)) {
        indentSize = "     "; // 이 번호에 속한 다음 문장들의 들여쓰기
        return "    " + line; // 번호 자체를 들여씀
      }
      // 일반 문장 (현재 단계의 들여쓰기 적용)
      return indentSize + line;
    })
    .join("\n");
}
