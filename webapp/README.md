# webapp — Frontend SPA React (Lash Store / LSSPVI)

Aplicación web SPA responsive en **React 19 + TypeScript + Vite + Tailwind CSS v4** para el punto de venta e inventario por lotes (FEFO/FIFO) de **Lash Store**.

## Stack técnico

- **React 19 + TypeScript + Vite** (puerto local `7420`).
- **Tailwind CSS v4** con tokens editoriales de la identidad visual *Warm Clinical Beauty & Editorial Materiality* (`Cormorant Garamond` + `Plus Jakarta Sans`, lienzo papel algodón `#FAF5F6`, acento rubí satinado `#C91858` y semáforo de frescura en 4 estados).
- **Radix UI** (primitivos accesibles estilo shadcn/ui) + **Lucide React**.
- **React Router v7** + **TanStack Query v5** + **React Hook Form + Zod**.
- **Vitest + Testing Library** para pruebas unitarias y de componentes.

## Desarrollo local

El servidor de Vite reenvía automáticamente `/api/*` y `/actuator/*` hacia el backend Spring Boot (`http://localhost:7483` por defecto, configurable con `VITE_BACKEND_URL`).

```bash
cd webapp
npm install
npm run dev
```

## Scripts disponibles

- `npm run dev`: servidor de desarrollo en `http://localhost:7420`.
- `npm run typecheck`: verificación estricta de tipos TypeScript.
- `npm run lint`: verificación con ESLint.
- `npm run test`: suite de pruebas con Vitest.
- `npm run build`: compilación de producción en `dist/`.

> **Nota sobre seguridad temporal:** Mientras se implementa Spring Security (Iteración 5), la barra superior incluye un selector temporal de usuario operativo (los 4 usuarios semilla de `doc/IADRP_DDL.sql`) que inyecta automáticamente `idUsuario` / `idCajero` en las peticiones.
