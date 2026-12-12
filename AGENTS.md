# Bitácora SENA

## Qué es
App móvil Android para que el **docente** documente sus clases, haga
seguimientos y registre observaciones (cosas que no se cumplen o fallan).
El usuario es el docente, no el aprendiz.

## Funciones de la primera versión
1. Clases: crear, ver y editar (fecha, ficha, tema, descripción).
2. Seguimientos: asociados a una clase o ficha (fecha, detalle, estado).
3. Observaciones: qué falló o no se cumplió (fecha, clase, descripción,
   estado: pendiente o resuelta).
4. Historial: consultar y filtrar por ficha y fecha.

## Pantallas
- Inicio: clases recientes, observaciones pendientes y accesos rápidos.
- Clases
- Seguimientos
- Observaciones
- Perfil

## Diseño
- Android, 360x800. Fondo claro, tarjetas blancas redondeadas.
- Color principal: verde SENA. Naranja para estados pendientes.
- Barra inferior: Inicio, Clases, Seguimientos, Observaciones, Perfil.
- Reutilizar el estilo y los componentes del frame Home de Figma.
- Frame Home: https://www.figma.com/design/gfcuIBYurvkd2c4Ong2n26/Bitacora-SENA?node-id=5-20

## Técnica
- Kotlin con vistas XML y Material Components.
- Datos guardados en el celular con Room.

## Reglas
- Responder en español.
- Mostrar el plan y esperar aprobación antes de crear o cambiar algo.
- Una función o pantalla a la vez.
- No agregar funciones que no estén en este archivo.
- Usar solo datos de ejemplo inventados.