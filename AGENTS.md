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

## Perfil
- El docente guarda su nombre y área o programa.
- Botones: "Exportar copia de seguridad" e "Importar copia".
- Exportar: guarda un archivo con todos los datos en el lugar que el docente elija (selector de archivos del sistema), asegurando que la base de datos quede consistente al exportar.
- Importar: pide confirmación porque reemplaza los datos actuales; valida que el archivo sea de esta app y de una versión compatible; si falla no debe tocar los datos existentes; al importar con éxito reinicia la app.
- El respaldo incluye nombre y área del Perfil y se restauran solo si el reemplazo de la base de datos salió bien.
- El archivo de respaldo contiene datos de estudiantes y debe guardarse en un lugar seguro.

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