import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { ClipboardList, ChevronLeft, ChevronRight, Eye, RotateCcw } from 'lucide-react';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { EmptyState } from '@/components/shared/EmptyState';
import { PageHeader } from '@/components/shared/PageHeader';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Dialog, DialogContent } from '@/components/ui/Dialog';
import { Input, NativeSelect } from '@/components/ui/Input';
import { bitacoraApi, bitacoraKeys, type BitacoraFiltros } from '@/features/bitacora/api';
import { configuracionApi, configuracionKeys } from '@/features/configuracion/api';
import { formatearFechaHora } from '@/lib/formatters';
import { USUARIOS_SEMILLA } from '@/lib/usuarios-semilla';
import type { BitacoraEventoResponseDto } from '@/types/soporte';

function formatearJsonLegible(valor: unknown): string {
  if (valor === null || valor === undefined) return 'Sin valor previo';
  if (typeof valor === 'string') {
    try {
      return JSON.stringify(JSON.parse(valor), null, 2);
    } catch {
      return valor;
    }
  }
  return JSON.stringify(valor, null, 2);
}

const FILTROS_INICIALES: BitacoraFiltros = {
  modulo: '',
  idUsuario: '',
  accion: '',
  entidadAfectada: '',
  fechaDesde: '',
  fechaHasta: '',
  pagina: 0,
  tamano: 20,
};

export function BitacoraPage() {
  const [filtros, setFiltros] = React.useState<BitacoraFiltros>(FILTROS_INICIALES);
  const [eventoDetalle, setEventoDetalle] = React.useState<BitacoraEventoResponseDto | null>(null);

  const modulosQuery = useQuery({
    queryKey: configuracionKeys.modulos(),
    queryFn: () => configuracionApi.listarModulos(),
  });

  const bitacoraQuery = useQuery({
    queryKey: bitacoraKeys.list(filtros),
    queryFn: () => bitacoraApi.consultar(filtros),
  });

  const actualizarFiltro = <K extends keyof BitacoraFiltros>(
    campo: K,
    valor: BitacoraFiltros[K],
  ) => {
    setFiltros((prev) => ({
      ...prev,
      [campo]: valor,
      pagina: campo === 'pagina' ? (valor as number) : 0,
    }));
  };

  const pagina = bitacoraQuery.data;

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Auditoría Inmutable (Append-Only) · RF-04"
        titulo="Bitácora de Auditoría"
        descripcion="Trazabilidad completa de cambios de configuración, catálogo, recepción de lotes, descuentos y ventas."
        acciones={
          <Button
            variant="outline"
            size="sm"
            onClick={() => setFiltros(FILTROS_INICIALES)}
          >
            <RotateCcw className="h-3.5 w-3.5" /> Limpiar filtros
          </Button>
        }
      />

      {/* Filtros */}
      <div className="grid gap-3 rounded-2xl border border-hairline bg-white/55 p-4 sm:grid-cols-2 lg:grid-cols-6">
        <div>
          <label className="mb-1 block text-[11px] font-semibold text-mauve" htmlFor="bit-modulo">
            Módulo
          </label>
          <NativeSelect
            id="bit-modulo"
            value={filtros.modulo}
            onChange={(e) => actualizarFiltro('modulo', e.target.value)}
          >
            <option value="">Todos</option>
            {(modulosQuery.data ?? []).map((m) => (
              <option key={m.codigo} value={m.codigo}>
                {m.codigo}
              </option>
            ))}
          </NativeSelect>
        </div>

        <div>
          <label className="mb-1 block text-[11px] font-semibold text-mauve" htmlFor="bit-usuario">
            Usuario
          </label>
          <NativeSelect
            id="bit-usuario"
            value={filtros.idUsuario}
            onChange={(e) =>
              actualizarFiltro('idUsuario', e.target.value ? Number(e.target.value) : '')
            }
          >
            <option value="">Todos</option>
            {USUARIOS_SEMILLA.map((u) => (
              <option key={u.idUsuario} value={u.idUsuario}>
                {u.username} (ID {u.idUsuario})
              </option>
            ))}
          </NativeSelect>
        </div>

        <div>
          <label className="mb-1 block text-[11px] font-semibold text-mauve" htmlFor="bit-accion">
            Acción
          </label>
          <Input
            id="bit-accion"
            value={filtros.accion}
            onChange={(e) => actualizarFiltro('accion', e.target.value)}
            placeholder="Ej. ACTUALIZAR..."
          />
        </div>

        <div>
          <label className="mb-1 block text-[11px] font-semibold text-mauve" htmlFor="bit-entidad">
            Entidad
          </label>
          <Input
            id="bit-entidad"
            value={filtros.entidadAfectada}
            onChange={(e) => actualizarFiltro('entidadAfectada', e.target.value)}
            placeholder="Ej. lote_producto"
          />
        </div>

        <div>
          <label className="mb-1 block text-[11px] font-semibold text-mauve" htmlFor="bit-desde">
            Desde
          </label>
          <Input
            id="bit-desde"
            type="datetime-local"
            value={filtros.fechaDesde}
            onChange={(e) => actualizarFiltro('fechaDesde', e.target.value)}
          />
        </div>

        <div>
          <label className="mb-1 block text-[11px] font-semibold text-mauve" htmlFor="bit-hasta">
            Hasta
          </label>
          <Input
            id="bit-hasta"
            type="datetime-local"
            value={filtros.fechaHasta}
            onChange={(e) => actualizarFiltro('fechaHasta', e.target.value)}
          />
        </div>
      </div>

      {bitacoraQuery.isError ? <ApiErrorAlert error={bitacoraQuery.error} /> : null}

      {bitacoraQuery.isLoading ? (
        <p className="py-10 text-sm text-mauve">Consultando eventos de auditoría...</p>
      ) : !pagina || pagina.contenido.length === 0 ? (
        <EmptyState
          icono={<ClipboardList className="h-8 w-8" />}
          titulo="Sin eventos en la bitácora"
          descripcion="No se encontraron registros con los filtros seleccionados."
        />
      ) : (
        <>
          <div className="overflow-x-auto border-y border-hairline bg-white/45">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-hairline bg-silk/40 text-xs uppercase tracking-wider text-mauve">
                  <th className="px-4 py-3 font-semibold">Fecha</th>
                  <th className="px-4 py-3 font-semibold">Módulo</th>
                  <th className="px-4 py-3 font-semibold">Acción</th>
                  <th className="px-4 py-3 font-semibold">Entidad / ID</th>
                  <th className="px-4 py-3 font-semibold">Operador</th>
                  <th className="px-4 py-3 text-right font-semibold">Detalle</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline">
                {pagina.contenido.map((ev) => (
                  <tr key={ev.idBitacoraAuditoria} className="hover:bg-silk/25">
                    <td className="whitespace-nowrap px-4 py-3 text-xs text-mauve tabular-nums">
                      {formatearFechaHora(ev.fechaEvento)}
                    </td>
                    <td className="px-4 py-3">
                      <Badge variant="mauve">{ev.codigoModulo}</Badge>
                    </td>
                    <td className="px-4 py-3">
                      <code className="text-xs font-semibold text-ink">{ev.accion}</code>
                    </td>
                    <td className="px-4 py-3 text-xs text-ink">
                      {ev.entidadAfectada}
                      {ev.idRegistroAfectado ? ` #${ev.idRegistroAfectado}` : ''}
                    </td>
                    <td className="px-4 py-3 text-xs text-mauve">
                      <p className="font-medium text-ink">
                        {ev.usernameUsuario ?? (ev.idUsuario ? `ID ${ev.idUsuario}` : 'Sistema')}
                      </p>
                      {ev.usernameAutorizador ? (
                        <p className="text-[11px]">Autorizó: {ev.usernameAutorizador}</p>
                      ) : null}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => setEventoDetalle(ev)}
                        aria-label={`Ver detalle del evento ${ev.idBitacoraAuditoria}`}
                      >
                        <Eye className="h-3.5 w-3.5" /> Ver JSON
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Paginación */}
          <div className="flex flex-wrap items-center justify-between gap-3 text-xs text-mauve">
            <p>
              Mostrando página <strong className="text-ink">{pagina.pagina + 1}</strong> de{' '}
              <strong className="text-ink">{Math.max(1, pagina.totalPaginas)}</strong> ·{' '}
              <strong className="text-ink">{pagina.totalElementos}</strong> eventos en total
            </p>
            <div className="flex items-center gap-2">
              <Button
                size="sm"
                variant="outline"
                disabled={pagina.pagina <= 0}
                onClick={() => actualizarFiltro('pagina', pagina.pagina - 1)}
              >
                <ChevronLeft className="h-3.5 w-3.5" /> Anterior
              </Button>
              <Button
                size="sm"
                variant="outline"
                disabled={pagina.ultima}
                onClick={() => actualizarFiltro('pagina', pagina.pagina + 1)}
              >
                Siguiente <ChevronRight className="h-3.5 w-3.5" />
              </Button>
            </div>
          </div>
        </>
      )}

      {/* Modal Diff / JSON */}
      <Dialog
        open={Boolean(eventoDetalle)}
        onOpenChange={(open) => !open && setEventoDetalle(null)}
      >
        <DialogContent
          title={eventoDetalle ? `Evento #${eventoDetalle.idBitacoraAuditoria}` : ''}
          description={
            eventoDetalle
              ? `${eventoDetalle.accion} · ${eventoDetalle.entidadAfectada} (${formatearFechaHora(eventoDetalle.fechaEvento)})`
              : undefined
          }
          className="max-w-3xl"
        >
          {eventoDetalle ? (
            <div className="space-y-4">
              <div className="flex flex-wrap gap-3 text-xs text-mauve">
                <span>
                  Módulo: <strong className="text-ink">{eventoDetalle.codigoModulo}</strong>
                </span>
                <span>
                  Usuario:{' '}
                  <strong className="text-ink">
                    {eventoDetalle.usernameUsuario ?? 'Sistema'}
                  </strong>
                </span>
                {eventoDetalle.ipOrigen ? (
                  <span>
                    IP: <strong className="text-ink">{eventoDetalle.ipOrigen}</strong>
                  </span>
                ) : null}
              </div>

              <div className="grid gap-4 md:grid-cols-2">
                <div>
                  <p className="eyebrow mb-1.5">Valor Anterior</p>
                  <pre className="max-h-72 overflow-auto rounded-xl border border-hairline bg-silk/40 p-3 text-xs text-ink">
                    {formatearJsonLegible(eventoDetalle.valorAnterior)}
                  </pre>
                </div>
                <div>
                  <p className="eyebrow mb-1.5">Valor Nuevo</p>
                  <pre className="max-h-72 overflow-auto rounded-xl border border-hairline bg-semaforo-normal-bg/50 p-3 text-xs text-ink">
                    {formatearJsonLegible(eventoDetalle.valorNuevo)}
                  </pre>
                </div>
              </div>
            </div>
          ) : null}
        </DialogContent>
      </Dialog>
    </div>
  );
}
