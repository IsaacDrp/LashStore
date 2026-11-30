import { Button } from '@/components/ui/Button';
import { Dialog, DialogContent } from '@/components/ui/Dialog';

interface ConfirmDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  titulo: string;
  descripcion: string;
  textoConfirmar?: string;
  cargando?: boolean;
  onConfirmar: () => void;
}

export function ConfirmDialog({
  open,
  onOpenChange,
  titulo,
  descripcion,
  textoConfirmar = 'Confirmar',
  cargando = false,
  onConfirmar,
}: ConfirmDialogProps) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent title={titulo} description={descripcion} className="max-w-md">
        <div className="mt-4 flex justify-end gap-2">
          <Button
            variant="outline"
            onClick={() => onOpenChange(false)}
            disabled={cargando}
          >
            Cancelar
          </Button>
          <Button variant="danger" onClick={onConfirmar} disabled={cargando}>
            {cargando ? 'Procesando...' : textoConfirmar}
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}
