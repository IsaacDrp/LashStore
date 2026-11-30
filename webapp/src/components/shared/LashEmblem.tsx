import { cn } from '@/lib/cn';

interface LashEmblemProps {
  className?: string;
  width?: number;
  height?: number;
}

/**
 * Emblema canónico oficial de Lash Store Texcoco (identidad visual v2).
 */
export function LashEmblem({ className, width = 56, height = 27 }: LashEmblemProps) {
  return (
    <svg
      viewBox="0 0 120 58"
      width={width}
      height={height}
      className={cn('shrink-0', className)}
      aria-label="Emblema Lash Store"
      role="img"
    >
      <path d="M16 22 Q60 2 104 20 Q60 9 16 22 Z" fill="currentColor" />
      <path
        d="M24 32 Q60 48 96 30"
        fill="none"
        stroke="currentColor"
        strokeWidth="2.5"
        strokeLinecap="round"
      />
      <path
        d="M29 35 L20 45 M37 38 L31 50 M46 40 L42 53 M55 41 L54 55 M65 41 L66 55 M74 40 L78 53 M83 38 L89 50 M91 34 L100 44"
        stroke="currentColor"
        strokeWidth="1.9"
        strokeLinecap="round"
      />
    </svg>
  );
}
