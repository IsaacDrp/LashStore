import * as React from 'react';
import { cn } from '@/lib/cn';

export type InputProps = React.InputHTMLAttributes<HTMLInputElement>;

export const Input = React.forwardRef<HTMLInputElement, InputProps>(
  ({ className, ...props }, ref) => (
    <input
      ref={ref}
      className={cn(
        'flex h-9 w-full rounded-lg border border-hairline bg-white/85 px-3 py-1.5 text-sm text-ink placeholder:text-mauve/60 transition-colors focus:border-ruby focus:outline-none focus:ring-2 focus:ring-ruby/20 disabled:cursor-not-allowed disabled:bg-silk/50 disabled:text-mauve',
        className,
      )}
      {...props}
    />
  ),
);
Input.displayName = 'Input';

export type TextareaProps = React.TextareaHTMLAttributes<HTMLTextAreaElement>;

export const Textarea = React.forwardRef<HTMLTextAreaElement, TextareaProps>(
  ({ className, ...props }, ref) => (
    <textarea
      ref={ref}
      className={cn(
        'flex min-h-[76px] w-full rounded-lg border border-hairline bg-white/85 px-3 py-2 text-sm text-ink placeholder:text-mauve/60 transition-colors focus:border-ruby focus:outline-none focus:ring-2 focus:ring-ruby/20 disabled:cursor-not-allowed disabled:bg-silk/50 disabled:text-mauve',
        className,
      )}
      {...props}
    />
  ),
);
Textarea.displayName = 'Textarea';

export type NativeSelectProps = React.SelectHTMLAttributes<HTMLSelectElement>;

export const NativeSelect = React.forwardRef<HTMLSelectElement, NativeSelectProps>(
  ({ className, ...props }, ref) => (
    <select
      ref={ref}
      className={cn(
        'flex h-9 w-full rounded-lg border border-hairline bg-white/85 px-3 py-1.5 text-sm text-ink transition-colors focus:border-ruby focus:outline-none focus:ring-2 focus:ring-ruby/20 disabled:cursor-not-allowed disabled:bg-silk/50 disabled:text-mauve',
        className,
      )}
      {...props}
    />
  ),
);
NativeSelect.displayName = 'NativeSelect';
