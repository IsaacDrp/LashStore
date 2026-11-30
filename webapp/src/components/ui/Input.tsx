import * as React from 'react';
import { ChevronDown } from 'lucide-react';
import { cn } from '@/lib/cn';

const campoBase =
  'w-full rounded-lg border border-line-strong bg-white text-sm text-ink shadow-xs transition-colors placeholder:text-mauve-soft hover:border-mauve-soft/60 focus:border-ruby focus:outline-none focus:ring-3 focus:ring-ruby/15 disabled:cursor-not-allowed disabled:bg-cotton disabled:text-mauve';

export type InputProps = React.InputHTMLAttributes<HTMLInputElement>;

export const Input = React.forwardRef<HTMLInputElement, InputProps>(
  ({ className, ...props }, ref) => (
    <input ref={ref} className={cn(campoBase, 'flex h-9 px-3 py-1.5', className)} {...props} />
  ),
);
Input.displayName = 'Input';

export type TextareaProps = React.TextareaHTMLAttributes<HTMLTextAreaElement>;

export const Textarea = React.forwardRef<HTMLTextAreaElement, TextareaProps>(
  ({ className, ...props }, ref) => (
    <textarea
      ref={ref}
      className={cn(campoBase, 'flex min-h-[76px] px-3 py-2', className)}
      {...props}
    />
  ),
);
Textarea.displayName = 'Textarea';

export interface NativeSelectProps extends React.SelectHTMLAttributes<HTMLSelectElement> {
  /** Clases para el contenedor (ancho, márgenes). */
  wrapperClassName?: string;
}

/**
 * Select nativo (compatible con react-hook-form `register`) sin la apariencia del navegador.
 */
export const NativeSelect = React.forwardRef<HTMLSelectElement, NativeSelectProps>(
  ({ className, wrapperClassName, ...props }, ref) => (
    <div className={cn('relative w-full', wrapperClassName)}>
      <select
        ref={ref}
        className={cn(
          campoBase,
          'h-9 cursor-pointer appearance-none py-1.5 pl-3 pr-9',
          className,
        )}
        {...props}
      />
      <ChevronDown
        aria-hidden="true"
        className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-mauve"
      />
    </div>
  ),
);
NativeSelect.displayName = 'NativeSelect';
