<%@ page pageEncoding="UTF-8" %>
<%@ include file="cabecera.jspf" %>
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/mantenimiento.css?v=4">
<script defer src="${pageContext.request.contextPath}/js/mantenimiento.js?v=4"></script>
<div class="back-row"><a class="secondary-button" href="MantenimientoServlet"><i class="fa-solid fa-arrow-left" aria-hidden="true"></i>Volver a mantenimientos</a></div>
<div class="page-heading"><h1>${registro.id > 0 ? 'Editar programación' : 'Programar mantenimiento'}</h1><p>Defina la intervención y revise su alcance antes de confirmar.</p></div>
<c:if test="${not empty error}"><p class="crud-message crud-error" role="alert"><i class="fa-solid fa-circle-exclamation" aria-hidden="true"></i><c:out value="${error}"/></p></c:if>
<c:set var="alcance" value="${param.alcance != null ? param.alcance : registro.estacionId > 0 ? 'ESTACION' : registro.segmentoId > 0 ? 'SEGMENTO' : ''}"/>
<article class="panel maintenance-wizard-panel">
<form method="post" action="MantenimientoServlet" class="crud-form maintenance-wizard" id="registro-form" data-maintenance-wizard><input type="hidden" name="csrf" value="${csrfAcceso}">
<input type="hidden" name="action" value="${registro.id > 0 ? 'actualizar' : 'crear'}">
<input type="hidden" name="id" value="${registro.id}">
<input type="hidden" name="revision" value="${registro.revision}">
<nav class="maintenance-steps" aria-label="Pasos de programación"><ol>
<li data-step-indicator="0" aria-current="step"><span>1</span><strong>Tipo e infraestructura</strong></li>
<li data-step-indicator="1"><span>2</span><strong>Programación</strong></li>
<li data-step-indicator="2"><span>3</span><strong>Revisión</strong></li>
</ol></nav>
<p class="maintenance-step-status" data-step-status aria-live="polite">Paso 1 de 3 · Tipo e infraestructura</p>
<section data-maintenance-step="0" aria-labelledby="paso-tipo">
<h2 id="paso-tipo" tabindex="-1">¿Qué mantenimiento desea programar?</h2>
<p class="maintenance-helper">Seleccione el tipo de trabajo y una sola infraestructura.</p>
<fieldset class="crud-fields">
<div class="form-field crud-wide"><label for="tipoId">Tipo de mantenimiento</label><select id="tipoId" name="tipoId" required><option value="">Seleccione el tipo</option><c:forEach var="opcion" items="${tipos}"><option value="${opcion.id}" ${(param.tipoId != null ? param.tipoId : registro.tipoId) == opcion.id ? 'selected' : ''}><c:out value="${etiquetas[opcion.nombre]}"/></option></c:forEach></select></div>
<fieldset class="maintenance-scope crud-wide"><legend>¿Dónde se realizará?</legend><div class="maintenance-scope-options">
<label><input type="radio" name="alcance" value="ESTACION" required ${alcance == 'ESTACION' ? 'checked' : ''}><span><i class="fa-solid fa-tower-broadcast" aria-hidden="true"></i><strong>Estación</strong><small>Intervenir una estación de la red.</small></span></label>
<label><input type="radio" name="alcance" value="SEGMENTO" required ${alcance == 'SEGMENTO' ? 'checked' : ''}><span><i class="fa-solid fa-diagram-project" aria-hidden="true"></i><strong>Segmento</strong><small>Intervenir un tramo entre estaciones.</small></span></label>
</div><p data-scope-error class="maintenance-inline-error" role="alert" hidden>Seleccione estación o segmento.</p></fieldset>
<div class="form-field crud-wide" data-scope-field="ESTACION"><label for="estacionId">Estación a intervenir</label><select id="estacionId" name="estacionId"><option value="">Seleccione una estación</option><c:forEach var="opcion" items="${estaciones}"><option value="${opcion.id}" ${(param.estacionId != null ? param.estacionId : registro.estacionId) == opcion.id ? 'selected' : ''}><c:out value="${opcion.nombre}"/></option></c:forEach></select></div>
<div class="form-field crud-wide" data-scope-field="SEGMENTO"><label for="segmentoId">Segmento a intervenir</label><select id="segmentoId" name="segmentoId"><option value="">Seleccione un segmento</option><c:forEach var="opcion" items="${segmentos}"><option value="${opcion.id}" ${(param.segmentoId != null ? param.segmentoId : registro.segmentoId) == opcion.id ? 'selected' : ''}><c:out value="${opcion.nombre}"/></option></c:forEach></select></div>
</fieldset></section>
<section data-maintenance-step="1" aria-labelledby="paso-programacion">
<h2 id="paso-programacion" tabindex="-1">¿Cuándo se realizará y qué se hará?</h2>
<p class="maintenance-helper">Estas fechas definen la ventana prevista. El inicio y el cierre reales se registrarán durante la ejecución. Horario de Perú (UTC−5).</p>
<fieldset class="crud-fields">
<div class="form-field"><label for="inicio">Inicio programado</label><input id="inicio" name="inicio" type="datetime-local" required value="<c:out value='${param.inicio != null ? param.inicio : registro.inicio}'/>"></div>
<div class="form-field"><label for="fin">Fin programado</label><input id="fin" name="fin" type="datetime-local" required value="<c:out value='${param.fin != null ? param.fin : registro.fin}'/>"></div>
<div class="maintenance-duration crud-wide"><i class="fa-regular fa-clock" aria-hidden="true"></i><span>Duración estimada: <strong data-maintenance-duration>Seleccione las fechas</strong></span></div>
<div class="form-field crud-wide"><label for="descripcion">Descripción del trabajo previsto</label><textarea id="descripcion" name="descripcion" rows="4" maxlength="2000" required placeholder="Describa el objetivo y el trabajo que se realizará."><c:out value="${param.descripcion != null ? param.descripcion : registro.descripcion}"/></textarea><small>Las actividades realizadas y el resultado se registrarán después de iniciar el mantenimiento.</small></div>
</fieldset></section>
<section data-maintenance-step="2" aria-labelledby="paso-revision">
<h2 id="paso-revision" tabindex="-1">Revise la programación</h2>
<p class="maintenance-helper">El mantenimiento quedará en estado <strong>Programado</strong>.</p>
<dl class="maintenance-summary">
<div><dt>Tipo</dt><dd data-review="tipo"></dd></div><div><dt>Infraestructura</dt><dd data-review="elemento"></dd></div>
<div><dt>Inicio programado</dt><dd data-review="inicio"></dd></div><div><dt>Fin programado</dt><dd data-review="fin"></dd></div>
<div><dt>Duración estimada</dt><dd data-review="duracion"></dd></div><div><dt>Registrado por</dt><dd><c:out value="${autorRegistro}"/></dd></div>
<div class="maintenance-summary-wide"><dt>Descripción del trabajo previsto</dt><dd data-review="descripcion"></dd></div>
</dl>
<div class="maintenance-impact-heading"><div><h3>Servicios y clientes que podrían verse afectados</h3><p data-maintenance-impact-status role="status">Seleccione la infraestructura para consultar el impacto.</p></div><button class="secondary-button" type="button" data-maintenance-impact-retry>Actualizar consulta</button></div>
<div class="table-container"><table class="maintenance-impact-table"><thead><tr><th>Servicio</th><th>Cliente</th><th>Capacidad (Tbps)</th><th>Estado del servicio</th></tr></thead><tbody data-maintenance-impact-body></tbody></table></div>
<p class="maintenance-helper">Estos servicios utilizan la infraestructura seleccionada y podrían verse afectados durante el mantenimiento.</p>
</section>
<noscript><p class="crud-message crud-error">Active JavaScript para usar la programación por pasos.</p></noscript>
<div class="form-actions maintenance-wizard-actions">
<a class="danger-button" href="MantenimientoServlet">Cancelar</a>
<button type="button" class="secondary-button" data-maintenance-back hidden><i class="fa-solid fa-arrow-left" aria-hidden="true"></i>Anterior</button>
<button type="button" class="primary-button" data-maintenance-next>Siguiente<i class="fa-solid fa-arrow-right" aria-hidden="true"></i></button>
<button type="submit" class="primary-button" data-maintenance-save hidden><i class="fa-solid fa-check" aria-hidden="true"></i>${registro.id > 0 ? 'Guardar programación' : 'Confirmar programación'}</button>
</div></form></article>
<%@ include file="pie.jspf" %>
