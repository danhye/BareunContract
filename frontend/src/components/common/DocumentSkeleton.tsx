import { motion } from "framer-motion";

interface DocumentSkeletonProps {
    width: number;
}

// Toss-style shimmer component
const ShimmerOverlay = () => (
    <motion.div
        className="absolute inset-0 pointer-events-none"
        initial={{ x: "-100%" }}
        animate={{ x: "100%" }}
        transition={{
            duration: 1.5,
            repeat: Infinity,
            ease: "linear",
        }}
        style={{
            background:
                "linear-gradient(90deg, transparent 0%, rgba(255,255,255,0.4) 50%, transparent 100%)",
            width: "100%",
            zIndex: 5,
        }}
    />
);

const DocumentSkeleton = ({ width }: DocumentSkeletonProps) => {
    // A4 ratio is approx 1:1.414
    const height = width * 1.414;

    // Use fixed pseudo-random widths for purity
    const getLineWidth = (index: number) => {
        const sequence = [85, 92, 78, 88, 95, 82, 90, 84, 89, 93, 80, 87, 85, 92, 78];
        return sequence[index % sequence.length];
    };

    return (
        <div
            style={{ width, height }}
            className="bg-white rounded-sm shadow-sm overflow-hidden flex flex-col p-[10%] relative"
        >
            <div className="space-y-[4%] w-full relative">
                {/* Title area */}
                <div className="h-[2.5%] w-[30%] bg-slate-100 rounded-md mb-[8%] relative overflow-hidden">
                    <ShimmerOverlay />
                </div>

                {/* Text lines */}
                {[...Array(12)].map((_, i) => (
                    <div
                        key={`line-1-${i}`}
                        className="h-[1%] bg-slate-100 rounded-sm relative overflow-hidden"
                        style={{ width: `${getLineWidth(i)}%` }}
                    >
                        <ShimmerOverlay />
                    </div>
                ))}

                {/* Section gap */}
                <div className="h-[4%]" />

                {/* Second section */}
                <div className="h-[2%] w-[20%] bg-slate-100 rounded-md mb-[4%] relative overflow-hidden">
                    <ShimmerOverlay />
                </div>
                {[...Array(15)].map((_, i) => (
                    <div
                        key={`line-2-${i}`}
                        className="h-[1%] bg-slate-100 rounded-sm relative overflow-hidden"
                        style={{ width: `${getLineWidth(i + 12)}%` }}
                    >
                        <ShimmerOverlay />
                    </div>
                ))}
            </div>

            {/* Global passing shimmer for extra "active" feel */}
            <motion.div
                className="absolute inset-0 z-0 pointer-events-none"
                initial={{ opacity: 0.1 }}
                animate={{ opacity: [0.1, 0.15, 0.1] }}
                transition={{ duration: 2, repeat: Infinity }}
                style={{ background: "#f8fafc" }}
            />
        </div>
    );
};

export default DocumentSkeleton;
