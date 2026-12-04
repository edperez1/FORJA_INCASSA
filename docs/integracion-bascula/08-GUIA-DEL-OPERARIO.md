# Guía del operario

1. Abra INCASA con el iniciador e ingrese con su cuenta habitual.
2. Entre en Pesaje en Vivo. Lea el aviso bajo «Fuente de lectura». El sistema puede abrir y consultar producciones aunque no haya báscula.
3. Seleccione producción y entrada/salida, y complete el código de bobina o lote y los demás datos necesarios.
4. Para un peso físico espere «Báscula física conectada» y «ESTABLE». Compare el peso con el indicador de planta. Si aparece otra unidad o hay diferencias, detenga la captura y avise al responsable.
5. Pulse capturar. Cuando INCASA confirme el peso, complete el registro y guarde sin mover ni retirar la carga. Dispone de hasta dos minutos; si cambia el peso, se desconecta la báscula o vence el plazo, vuelva a capturar. El peso y la tara físicos no se modifican desde el navegador.
6. Revise folio y documento. Una captura física nueva debe indicar «Lectura física validada por el servidor».

## Si hay un fallo

El aviso indica qué revisar. No borre el formulario: el sistema conserva sus datos. Cuando el cable o el indicador vuelvan a funcionar, espere una nueva lectura estable y recapture. No se activa la simulación automáticamente al desconectarse la báscula.

Si su cuenta dispone del control «Reintentar conexión», puede utilizarlo después de revisar cable y alimentación. Para elegir otro COM o ver tramas solicite ayuda a alguien con permiso de Administración → Báscula. Consulte `07-ERRORES-Y-SOLUCIONES.md`.

## Contingencia manual

Utilice «Ingreso manual» solo según el procedimiento autorizado de planta. Introduzca el peso que observa y compruebe bruto, tara y neto. El registro y los documentos quedarán marcados como CONTINGENCIA MANUAL; no se presentan como lecturas físicas verificadas. La operación exige el permiso PESAR y queda auditada.

## Formación

«Activar Simulación de Báscula» genera pesos artificiales. No corresponde al indicador real. Por defecto el servidor rechaza guardar esos pesos. Los controles CERO/TARA/BRUTO de la pantalla funcionan únicamente dentro de esa simulación. En modo físico se utilizan los controles del propio indicador conforme al procedimiento de planta.

## Qué no cambia

Sigue usando las mismas producciones, entradas/salidas, historial, reportes y documentos. Las reglas de capacidad, tara, bobina, cantidades, merma, cierre y permisos siguen aplicándose. Si algo impide guardar, revise el aviso antes de repetir la operación.
