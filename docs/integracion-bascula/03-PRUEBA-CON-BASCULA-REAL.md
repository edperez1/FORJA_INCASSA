# Prueba presencial con indicador físico

La compatibilidad del Hiweight X10 queda pendiente. Este procedimiento prepara una prueba técnica, no una calibración ni una certificación metrológica.

1. Respalde SQL Server y use una producción identificada como prueba conforme al procedimiento de planta. No borre registros reales para probar.
2. Compile y arranque INCASA según 02. Mantenga `INCASA_BASCULA_SIMULAR=false` e `INCASA_ACEPTAR_SIMULADOR=false`. Primero confirme que el sistema abre aunque el indicador esté desconectado.
3. Revise el manual o menú del indicador: tipo eléctrico RS-232/RS-485, cableado, velocidad, paridad, bits, terminador, transmisión continua, unidad y códigos de estabilidad. No conecte interfaces eléctricas incompatibles.
4. Conecte el adaptador adecuado. En Administrador de dispositivos identifique el COM. Cierre terminales seriales, programas del fabricante y otras instancias que lo utilicen.
5. En Administración → Báscula seleccione ese COM, introduzca los parámetros reales y pulse «Guardar y probar conexión».
6. Abra «Diagnóstico de las últimas 20 tramas y errores». Copie unas muestras con plataforma vacía, carga en movimiento y carga estable. Verifique cómo se expresan bruto, tara, signo y unidad. Si aparecen líneas PARCIAL o HEX, revise terminador y codificación.
7. Configure el formato provisional solo si las tramas contienen información suficiente para identificar todos esos campos. Compare varias muestras completas. No quite las verificaciones para conseguir que un número aparezca.
8. Si el equipo emite otro protocolo, implemente el adaptador `ParserSerie` correspondiente y sus pruebas antes de permitir capturas físicas. Si faltan estabilidad o unidad confiables, mantenga el modo físico bloqueado y use contingencia según las reglas de planta.
9. En Pesaje en Vivo confirme «Báscula física conectada» solo al recibir datos válidos. Coloque una carga conocida y compare visor físico e INCASA, bruto, tara, neto y división. Durante movimiento debe aparecer «Esperando estabilización del peso» y quedar deshabilitada la captura.
10. Pulse capturar con el peso estable. El servidor confirma y reserva ese peso para su cuenta durante un máximo de dos minutos, para completar el formulario. Mantenga la carga inmóvil y la báscula conectada hasta guardar. Si cambia el peso o la tara, hay movimiento, desconexión o vence el plazo, capture nuevamente. La tara física viene de la trama y no se edita en el formulario.
11. Verifique el folio, origen, instantánea de equipo y auditoría. Descargue certificado y ticket; compruebe que indiquen lectura física validada. Una lectura identificada solo puede utilizarse una vez.
12. Desconecte el cable y compruebe que no se permite otro pesaje físico, que los campos del formulario se conservan y que historial, administración y producciones siguen funcionando. Reconecte y espere datos válidos nuevos.
13. Pruebe, de forma controlada, puerto inexistente, puerto ocupado y transmisión deshabilitada. Compruebe los mensajes y recomendaciones. Windows puede informar acceso denegado tanto por permisos como por puerto ocupado: no dé por comprobada una causa que el controlador no distingue.
14. Pruebe formación y contingencia: ningún documento debe identificar sus pesos como físicos. Con aceptación de simulador deshabilitada, el servidor debe rechazar su almacenamiento.
15. Registre fecha, técnico, modelo, versión del indicador, parámetros, tramas y resultados. Solo después de comprobar el manual y el equipo puede declararse compatibilidad con ese protocolo.

No use las teclas CERO/TARA/BRUTO del navegador sobre el hardware: están deshabilitadas en modo físico. Para ajustar el indicador durante esta prueba utilice su teclado siguiendo el procedimiento autorizado de planta.
