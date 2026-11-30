import * as React from 'react';
import { Package } from 'lucide-react';
import { cn } from '@/lib/cn';

interface ProductoThumbProps {
  src: string | null | undefined;
  alt: string;
  size?: 'sm' | 'md' | 'lg';
  className?: string;
}

const SIZE_CLASSES = {
  sm: 'h-10 w-10 rounded-lg',
  md: 'h-12 w-12 rounded-xl',
  lg: 'h-24 w-24 rounded-2xl',
};

export function ProductoThumb({ src, alt, size = 'sm', className }: ProductoThumbProps) {
  const [error, setError] = React.useState(false);

  React.useEffect(() => {
    setError(false);
  }, [src]);

  if (!src || error) {
    return (
      <div
        aria-hidden="true"
        className={cn(
          'flex shrink-0 items-center justify-center border border-hairline bg-silk/45 text-mauve/70',
          SIZE_CLASSES[size],
          className,
        )}
      >
        <Package className={size === 'lg' ? 'h-7 w-7' : 'h-4 w-4'} strokeWidth={1.5} />
      </div>
    );
  }

  return (
    <img
      src={src}
      alt={alt}
      loading="lazy"
      onError={() => setError(true)}
      className={cn(
        'shrink-0 border border-hairline bg-cotton object-cover',
        SIZE_CLASSES[size],
        className,
      )}
    />
  );
}
