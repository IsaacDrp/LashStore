import * as React from 'react';
import { useMutation } from '@tanstack/react-query';
import { Camera, Upload, Copy, Check, ExternalLink } from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { PageHeader } from '@/components/shared/PageHeader';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { useToast } from '@/components/ui/ToastProvider';
import { multimediaApi } from '@/features/multimedia/api';
import { obtenerMensajeError } from '@/lib/api-client';
import { formatearBytes } from '@/lib/formatters';
import type { ArchivoMultimediaResponseDto } from '@/types/soporte';

const MAX_BYTES = 10 * 1024 * 1024; // 10MB (spring.servlet.multipart.max-file-size)

export function MultimediaPage() {
  const { usuarioActivo } = useActiveUser();
  const { notify } = useToast();

  const [archivo, setArchivo] = React.useState<File | null>(null);
  const [previewLocal, setPreviewLocal] = React.useState<string | null>(null);
  const [descripcion, setDescripcion] = React.useState('');
  const [idMerma, setIdMerma] = React.useState('');
  const [errorLocal, setErrorLocal] = React.useState<string | null>(null);
  const [resultado, setResultado] = React.useState<ArchivoMultimediaResponseDto | null>(null);
  const [copiado, setCopiado] = React.useState(false);

  React.useEffect(() => {
    return () => {
      if (previewLocal) URL.revokeObjectURL(previewLocal);
    };
  }, [previewLocal]);

  const handleSeleccionArchivo = (file: File | null) => {
    setErrorLocal(null);
    if (!file) {
      setArchivo(null);
      setPreviewLocal(null);
      return;
    }
    if (!file.type.startsWith('image/')) {
      setErrorLocal('Selecciona un archivo de imagen válido (JPG, PNG, WebP).');
      return;
    }
    if (file.size > MAX_BYTES) {
      setErrorLocal('La imagen supera el límite máximo permitido de 10 MB.');
      return;
    }
    if (previewLocal) URL.revokeObjectURL(previewLocal);
    setArchivo(file);
    setPreviewLocal(URL.createObjectURL(file));
  };

  const subirMutation = useMutation({
    mutationFn: () => {
      if (!archivo) throw new Error('Selecciona una imagen primero');
      return multimediaApi.subirImagenPrueba({
        archivo,
        idUsuario: usuarioActivo.idUsuario,
        descripcion: descripcion.trim() || undefined,
        idMerma: idMerma.trim() ? Number(idMerma) : undefined,
      });
    },
    onSuccess: (resp) => {
      setResultado(resp);
      notify({
        tone: 'success',
        titulo: 'Imagen almacenada en Garage',
        descripcion: `Key: ${resp.objectKey}`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'Error al subir la imagen',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const copiarHash = async () => {
    if (!resultado) return;
    try {
      await navigator.clipboard.writeText(resultado.hashSha256);
      setCopiado(true);
      window.setTimeout(() => setCopiado(false), 2000);
    } catch {
      // Ignorar si clipboard no está disponible
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Almacenamiento S3 (Garage) + imgproxy WebP · RNF-03"
        titulo="Prueba Multimedia"
        descripcion="Carga de evidencia fotográfica compatible con cámara móvil, cálculo de hash SHA-256 y previsualización firmada WebP."
      />

      <div className="grid gap-6 lg:grid-cols-2">
        {/* Formulario de carga */}
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (archivo) subirMutation.mutate();
          }}
          className="space-y-4 rounded-2xl border border-hairline bg-white/55 p-6"
        >
          <div>
            <p className="eyebrow">Cargar Fotografía</p>
            <h2 className="mt-1 font-editorial text-2xl font-semibold text-ink">
              Subir a Garage S3
            </h2>
          </div>

          <label
            htmlFor="input-multimedia"
            className="flex cursor-pointer flex-col items-center justify-center rounded-2xl border border-dashed border-hairline bg-silk/30 px-6 py-8 text-center transition-colors hover:bg-silk/55"
          >
            <Camera className="h-8 w-8 text-mauve" />
            <p className="mt-2 text-sm font-medium text-ink">
              {archivo ? archivo.name : 'Toca para tomar foto o seleccionar imagen'}
            </p>
            <p className="mt-0.5 text-xs text-mauve">
              {archivo
                ? `${archivo.type} · ${formatearBytes(archivo.size)}`
                : 'JPG, PNG o WebP · Máximo 10 MB'}
            </p>
            <input
              id="input-multimedia"
              type="file"
              accept="image/*"
              capture="environment"
              className="sr-only"
              onChange={(e) => handleSeleccionArchivo(e.target.files?.[0] ?? null)}
            />
          </label>

          {previewLocal ? (
            <div className="overflow-hidden rounded-xl border border-hairline bg-white/70 p-2">
              <p className="mb-1 text-[11px] font-medium text-mauve">Vista previa local:</p>
              <img
                src={previewLocal}
                alt="Vista previa local"
                className="max-h-52 w-full rounded-lg object-contain"
              />
            </div>
          ) : null}

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="mm-desc">
                Descripción (opcional)
              </label>
              <Input
                id="mm-desc"
                value={descripcion}
                onChange={(e) => setDescripcion(e.target.value)}
                placeholder="Ej. Foto de lote caducado"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="mm-merma">
                ID de Merma (opcional)
              </label>
              <Input
                id="mm-merma"
                type="number"
                min="1"
                value={idMerma}
                onChange={(e) => setIdMerma(e.target.value)}
                placeholder="Dejar vacío para prueba"
              />
            </div>
          </div>

          {errorLocal ? (
            <p className="text-xs font-medium text-semaforo-retiro">{errorLocal}</p>
          ) : null}

          {subirMutation.isError ? <ApiErrorAlert error={subirMutation.error} /> : null}

          <Button
            type="submit"
            className="w-full"
            disabled={!archivo || subirMutation.isPending}
          >
            <Upload className="h-4 w-4" />
            {subirMutation.isPending ? 'Subiendo a Garage...' : 'Subir imagen y generar WebP'}
          </Button>
        </form>

        {/* Resultado devuelto por backend + preview WebP imgproxy */}
        <div className="space-y-4 rounded-2xl border border-hairline bg-white/55 p-6">
          <div>
            <p className="eyebrow">Resultado imgproxy + S3</p>
            <h2 className="mt-1 font-editorial text-2xl font-semibold text-ink">
              Previsualización WebP
            </h2>
          </div>

          {!resultado ? (
            <p className="py-12 text-center text-sm text-mauve">
              Sube una imagen para inspeccionar su <code>objectKey</code>, firma{' '}
              <code>SHA-256</code> y renderizado WebP desde <code>imgproxy</code>.
            </p>
          ) : (
            <div className="space-y-4">
              <div className="overflow-hidden rounded-xl border border-hairline bg-cotton p-2">
                <img
                  src={resultado.urlImgproxy}
                  alt={resultado.nombreOriginal}
                  className="max-h-72 w-full rounded-lg object-contain"
                />
              </div>

              <div className="space-y-2 border-t border-hairline pt-3 text-xs">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-mauve">Bucket / MIME</span>
                  <div className="flex items-center gap-1.5">
                    <Badge variant="mauve">{resultado.bucket}</Badge>
                    <Badge variant="neutral">{resultado.mimeType}</Badge>
                    <Badge variant="neutral">{formatearBytes(resultado.tamanoBytes)}</Badge>
                  </div>
                </div>

                <div>
                  <p className="text-mauve">Object Key</p>
                  <code className="mt-0.5 block break-all rounded-lg bg-silk/50 px-2.5 py-1.5 text-[11px] text-ink">
                    {resultado.objectKey}
                  </code>
                </div>

                <div>
                  <div className="flex items-center justify-between">
                    <p className="text-mauve">Hash SHA-256</p>
                    <button
                      type="button"
                      onClick={copiarHash}
                      className="inline-flex items-center gap-1 text-[11px] font-semibold text-ruby hover:underline cursor-pointer"
                    >
                      {copiado ? (
                        <>
                          <Check className="h-3 w-3" /> Copiado
                        </>
                      ) : (
                        <>
                          <Copy className="h-3 w-3" /> Copiar
                        </>
                      )}
                    </button>
                  </div>
                  <code className="mt-0.5 block break-all rounded-lg bg-silk/50 px-2.5 py-1.5 text-[11px] text-ink">
                    {resultado.hashSha256}
                  </code>
                </div>

                <div className="pt-1">
                  <a
                    href={resultado.urlImgproxy}
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center gap-1 text-xs font-semibold text-ruby hover:underline"
                  >
                    Abrir URL WebP firmada en nueva pestaña <ExternalLink className="h-3.5 w-3.5" />
                  </a>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
