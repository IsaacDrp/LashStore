import { Printer } from 'lucide-react';
import { LashEmblem } from '@/components/shared/LashEmblem';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { formatearFechaHora, formatearMoneda } from '@/lib/formatters';
import type { VentaResponseDto } from '@/types/ventas';

export function TicketVentaCard({ venta }: { venta: VentaResponseDto }) {
  return (
    <div className="print-only-ticket rounded-2xl border border-hairline bg-white/90 p-6 shadow-sm">
      <div className="flex flex-wrap items-start justify-between gap-4 border-b border-hairline pb-4">
        <div className="flex items-center gap-3">
          <LashEmblem width={48} height={24} className="text-ink" />
          <div>
            <p className="eyebrow">Comprobante de Venta · Lash Store</p>
            <h2 className="font-editorial text-2xl font-semibold text-ink">
              Folio {venta.folio}
            </h2>
            <p className="text-xs text-mauve">
              {formatearFechaHora(venta.fechaPago)} · Canal {venta.codigoCanalVenta} · Sesión caja #
              {venta.idCajaSesion}
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <Badge variant="success">{venta.codigoEstadoVenta}</Badge>
          <Button
            size="sm"
            variant="outline"
            className="no-print"
            onClick={() => window.print()}
          >
            <Printer className="h-3.5 w-3.5" /> Imprimir
          </Button>
        </div>
      </div>

      {/* Metadatos de pago */}
      <div className="grid gap-2 border-b border-hairline py-3 text-xs sm:grid-cols-3">
        <div>
          <span className="text-mauve">Método de pago:</span>{' '}
          <strong className="text-ink">{venta.codigoMetodoPago}</strong>
        </div>
        <div>
          <span className="text-mauve">Cliente:</span>{' '}
          <strong className="text-ink">{venta.clienteReferencia || 'Mostrador General'}</strong>
        </div>
        <div>
          <span className="text-mauve">Referencia:</span>{' '}
          <strong className="text-ink">{venta.referenciaPago || '—'}</strong>
        </div>
      </div>

      {/* Desglose Split-Batch por lote */}
      <div className="mt-4">
        <p className="eyebrow mb-2">Desglose por Lote (Split-Batch FEFO/FIFO)</p>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-hairline text-mauve">
                <th className="py-2 pr-2 font-semibold">Producto</th>
                <th className="px-2 py-2 font-semibold">Lote</th>
                <th className="px-2 py-2 text-right font-semibold">Cant.</th>
                <th className="px-2 py-2 text-right font-semibold">Precio</th>
                <th className="px-2 py-2 text-right font-semibold">Desc.</th>
                <th className="py-2 pl-2 text-right font-semibold">Subtotal</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-hairline/70">
              {venta.detalles.map((d) => (
                <tr key={d.idDetalleVenta}>
                  <td className="py-2 pr-2 font-medium text-ink">{d.nombreProducto}</td>
                  <td className="px-2 py-2">
                    <code className="rounded bg-silk/70 px-1.5 py-0.5 text-[11px] font-semibold text-ink">
                      {d.codigoLote}
                    </code>
                  </td>
                  <td className="px-2 py-2 text-right tabular-nums">{d.cantidad}</td>
                  <td className="px-2 py-2 text-right tabular-nums">
                    {formatearMoneda(d.precioVentaUnitario)}
                  </td>
                  <td className="px-2 py-2 text-right text-semaforo-urgencia tabular-nums">
                    {d.descuentoUnitario > 0 ? `-${formatearMoneda(d.descuentoUnitario)}` : '—'}
                  </td>
                  <td className="py-2 pl-2 text-right font-semibold text-ink tabular-nums">
                    {formatearMoneda(d.subtotalLinea)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Totales */}
      <div className="mt-4 flex flex-col items-end space-y-1 border-t border-hairline pt-4 text-sm tabular-nums">
        <div className="flex w-full max-w-xs justify-between text-xs text-mauve">
          <span>Subtotal bruto</span>
          <span>{formatearMoneda(venta.subtotal)}</span>
        </div>
        {venta.descuento > 0 ? (
          <div className="flex w-full max-w-xs justify-between text-xs text-semaforo-urgencia">
            <span>Descuentos por urgencia</span>
            <span>-{formatearMoneda(venta.descuento)}</span>
          </div>
        ) : null}
        {venta.impuesto > 0 ? (
          <div className="flex w-full max-w-xs justify-between text-xs text-mauve">
            <span>Impuestos</span>
            <span>{formatearMoneda(venta.impuesto)}</span>
          </div>
        ) : null}
        <div className="flex w-full max-w-xs justify-between border-t border-hairline pt-2 text-base font-bold text-ink">
          <span>Total pagado</span>
          <span>{formatearMoneda(venta.total)}</span>
        </div>
        {venta.montoRecibido !== null ? (
          <div className="flex w-full max-w-xs justify-between text-xs text-mauve">
            <span>Recibido</span>
            <span>{formatearMoneda(venta.montoRecibido)}</span>
          </div>
        ) : null}
        {venta.cambioDevuelto !== null ? (
          <div className="flex w-full max-w-xs justify-between text-xs font-semibold text-semaforo-normal">
            <span>Cambio devuelto</span>
            <span>{formatearMoneda(venta.cambioDevuelto)}</span>
          </div>
        ) : null}
      </div>

      <p className="mt-5 text-center text-[10px] uppercase tracking-[0.22em] text-mauve">
        Lash Store Texcoco · Belleza · Estilo · Confianza
      </p>
    </div>
  );
}
