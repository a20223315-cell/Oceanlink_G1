<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="referrer" content="no-referrer"><title>OceanLink - Acceso a tu cuenta</title>
<link rel="stylesheet" href="css/fonts.css"><link rel="stylesheet" href="css/base.css"><link rel="stylesheet" href="css/theme.css"><link rel="stylesheet" href="css/crud.css"><link rel="stylesheet" href="css/vendor/fontawesome.css"><link rel="stylesheet" href="css/correcciones.css?v=1"><link rel="stylesheet" href="css/interfaz.css?v=20261118-ui6"><script defer src="js/acceso-ui.js?v=20261125-cuenta6"></script></head>
<body class="app-page ${param.modal == '1' ? 'access-popup-page' : ''}" style="background:#edf6f8"><main class="access-card">
<img class="access-logo" src="assets/oceanlink-logo.svg" width="190" alt="OceanLink">
<h1>${modoAcceso == 'conflicto' ? 'Sesión de otra cuenta abierta' : modoAcceso == 'recuperar' ? 'Recuperar acceso' : modoAcceso == 'restablecer' ? 'Establecer nueva contraseña' : 'Cambiar contraseña'}</h1>
<c:if test="${primerAcceso}"><p class="access-note">Antes de ingresar, reemplaza tu contraseña temporal por una propia.</p></c:if>
<c:choose><c:when test="${modoAcceso == 'conflicto'}"><div class="access-note" role="alert"><p>Ya hay otra cuenta conectada en este navegador.</p><p>Abre este mismo enlace desde el correo en una ventana privada u otro perfil del navegador para restablecer la contraseña de su titular.</p><p>La sesión actual se conserva. Otra pestaña normal comparte esa misma sesión.</p></div><a class="secondary-button" href="LoginServlet"><i class="fa-solid fa-arrow-left" aria-hidden="true"></i> Volver a mi sesión</a></c:when><c:otherwise><form method="post" action="AccesoServlet${param.modal == '1' ? '?modal=1' : ''}" data-access-form>
<input type="hidden" name="csrf" value="<c:out value='${csrf}'/>"><input type="hidden" name="action" value="<c:out value='${modoAcceso}'/>">
<p class="access-message ${not empty errorAcceso ? 'access-error' : ''}" data-access-message role="${not empty errorAcceso ? 'alert' : 'status'}" tabindex="-1" ${empty errorAcceso && empty mensajeAcceso ? 'hidden' : ''}><c:out value="${not empty errorAcceso ? errorAcceso : mensajeAcceso}"/></p>
<c:choose><c:when test="${modoAcceso == 'recuperar'}">
<p>Escribe tu correo corporativo o código de usuario. Recibirás las instrucciones en tu correo personal registrado.</p>
<div class="access-field"><label for="identificador">Correo corporativo o código</label><input id="identificador" name="identificador" required maxlength="254" autocomplete="username" placeholder="USR-0002 o usuario@oceanlink.pe" aria-describedby="identificador-error"><small class="field-error" id="identificador-error" data-field-error="identificador" hidden></small></div>
<p class="field-help support-help">¿Sin acceso a tu correo personal? <c:choose><c:when test="${not empty correoSoporte}">Escríbenos a <button class="support-link" type="button" data-copy-support aria-label="Copiar correo de soporte" title="Haz clic para copiar el correo"><c:out value="${correoSoporte}"/></button><span class="support-copy-status" role="status" aria-live="polite"></span></c:when><c:otherwise>Comunícate con el administrador.</c:otherwise></c:choose></p>
</c:when><c:otherwise>
<c:if test="${modoAcceso == 'restablecer'}"><input type="hidden" name="token" value="<c:out value='${param.token}'/>"></c:if>
<c:set var="prefijoClave" value="acceso-"/><c:set var="mostrarClaveActual" value="${modoAcceso == 'cambiar'}"/><%@ include file="claveCampos.jspf" %>
<p class="access-session-note">Al guardar, tendrás que iniciar sesión nuevamente.</p>
</c:otherwise></c:choose>
<div class="access-actions"><c:if test="${!primerAcceso}"><button class="danger-button" type="button" data-access-cancel data-return-url="${modoAcceso == 'cambiar' ? 'LoginServlet' : 'LoginServlet'}">${param.modal == '1' ? 'Cancelar' : 'Volver'}</button></c:if><button class="primary-button" type="submit">${modoAcceso == 'recuperar' ? 'Enviar instrucciones' : 'Guardar contraseña'}</button></div>
</form></c:otherwise></c:choose>
<div class="access-links"><c:if test="${primerAcceso}"><a href="LogoutServlet">Cerrar sesión</a></c:if><c:if test="${modoAcceso != 'recuperar' && not empty correoSoporte}"><a href="mailto:<c:out value='${correoSoporte}'/>">Contactar soporte</a></c:if></div>
</main></body></html>
