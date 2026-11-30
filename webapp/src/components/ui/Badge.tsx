import * as React from 'react';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/cn';

const badgeVariants = cva(
  'inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-medium whitespace-nowrap',
  {
    variants: {
      variant: {
        neutral: 'border-hairline bg-silk/70 text-ink',
        mauve: 'border-hairline bg-white/75 text-mauve',
        ruby: 'border-ruby/25 bg-semaforo-retiro-bg text-ruby-dark',
        success: 'border-semaforo-normal/25 bg-semaforo-normal-bg text-semaforo-normal',
        warning: 'border-semaforo-preventiva/25 bg-semaforo-preventiva-bg text-semaforo-preventiva',
        urgency: 'border-semaforo-urgencia/25 bg-semaforo-urgencia-bg text-semaforo-urgencia',
        danger: 'border-semaforo-retiro/30 bg-semaforo-retiro-bg text-semaforo-retiro',
      },
    },
    defaultVariants: {
      variant: 'neutral',
    },
  },
);

export interface BadgeProps
  extends React.HTMLAttributes<HTMLSpanElement>,
    VariantProps<typeof badgeVariants> {}

export function Badge({ className, variant, ...props }: BadgeProps) {
  return <span className={cn(badgeVariants({ variant, className }))} {...props} />;
}
