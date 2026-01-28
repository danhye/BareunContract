import { BrowserRouter, Routes, Route } from "react-router-dom";
import MobileLayout from "./layout/MobileLayout";
import Home from "./pages/Home";
import Chat from "./pages/Chat";
import Result from "./pages/Result";
import Preview from "./pages/Preview";
import AnalysisLoading from "./pages/AnalysisLoading";

import GlobalModal from "./components/common/GlobalModal";

function App() {
  return (
    <BrowserRouter>
      <GlobalModal />
      <Routes>
        <Route path="/" element={<MobileLayout />}>
          <Route index element={<Home />} />
          <Route path="chat" element={<Chat />} />
          <Route path="result" element={<Result />} />
        </Route>
        <Route path="/preview" element={<Preview />} />
        <Route path="/analysis-loading" element={<AnalysisLoading />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
