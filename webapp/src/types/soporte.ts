export type TipoDatoConfiguracion = 'STRING' | 'INT' | 'DECIMAL' | 'BOOLEAN' | 'TIME';

export interface ModuloSistemaDto {
  idModuloSistema: number;
  codigo: string;
  nombre: string;
  rutaVista: string;
  descripcion: string | null;
  activo: boolean;
}

export interface ConfiguracionParametroDto {
  idConfiguracion: number;
  clave: string;
  valor: string;
  tipoDato: TipoDatoConfiguracion;
  rangoValido: string | null;
  valorDefecto: string;
  editableEnVista: boolean;
  descripcion: string | null;
  fechaActualizacion: string;
  codigoModulo: string;
  nombreModulo: string;
  idUsuarioModifico: number | null;
}

export interface ConfiguracionActualizarRequestDto {
  valor: string;
  idUsuario: number;
}

export interface ConfiguracionRestaurarRequestDto {
  idUsuario: number;
}

export interface SchedulerConfigResponseDto {
  clave: string;
  expresionCron: string;
  expresionDefecto: string;
  zonaHoraria: string;
  schedulerHabilitado: boolean;
  proximaEjecucion: string | null;
  ultimaEjecucion: string | null;
}

export interface SchedulerConfigActualizarRequestDto {
  expresionCron: string;
  idUsuario: number;
}

export interface BitacoraEventoResponseDto {
  idBitacoraAuditoria: number;
  fechaEvento: string;
  codigoModulo: string;
  nombreModulo: string;
  accion: string;
  entidadAfectada: string;
  idRegistroAfectado: string | null;
  valorAnterior: unknown;
  valorNuevo: unknown;
  ipOrigen: string | null;
  idUsuario: number | null;
  usernameUsuario: string | null;
  idUsuarioAutorizador: number | null;
  usernameAutorizador: string | null;
}

export interface ArchivoMultimediaResponseDto {
  objectKey: string;
  bucket: string;
  nombreOriginal: string;
  mimeType: string;
  tamanoBytes: number;
  hashSha256: string;
  urlImgproxy: string;
  idEvidenciaArchivo: number | null;
}
