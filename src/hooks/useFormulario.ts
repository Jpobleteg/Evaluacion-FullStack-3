import { useState } from "react";

type ReglasFormulario<T extends Record<string, any>> = Record<string, (valor: any, valores: T) => string>;

/* =========================================================
   useFormulario — validación de formularios con React.
   reglas = { idCampo: (valor, valores) => "mensaje" | "" }
   Se valida al escribir (onChange), al salir del campo (onBlur)
   y al enviar, igual que en la versión HTML original.
   dependientes = { correo: ["correo2"] } revalida la confirmación
   cuando cambia el campo original.
   ========================================================= */
export function useFormulario<T extends Record<string, any>>(
  inicial: T,
  reglas: ReglasFormulario<T>,
  dependientes: Record<string, string[]> = {}
) {
  const [valores, setValores] = useState<T>(inicial);
  const [errores, setErrores] = useState<Record<string, string>>({});
  const [resumen, setResumen] = useState("");

  const calcular = (id, vals) => (reglas[id] ? reglas[id](vals[id] ?? "", vals) : "");

  const validarCampo = (id, vals = valores) => {
    if (!reglas[id]) return true;
    const msg = calcular(id, vals);
    setErrores(e => ({ ...e, [id]: msg }));
    return !msg;
  };

  const cambiarValor = (id, valor) => {
    const nuevos = { ...valores, [id]: valor };
    setValores(nuevos);
    const extra = {};
    (dependientes[id] || []).forEach(dep => {
      if (nuevos[dep]) extra[dep] = calcular(dep, nuevos);
    });
    if (reglas[id]) extra[id] = calcular(id, nuevos);
    if (Object.keys(extra).length) setErrores(e => ({ ...e, ...extra }));
    return nuevos;
  };

  const alCambiar = e => {
    const { id, type, value, checked } = e.target;
    cambiarValor(id, type === "checkbox" ? checked : value);
  };

  const alSalir = e => validarCampo(e.target.id);

  /* Clase de Bootstrap según el estado del campo: is-invalid / is-valid */
  const clase = id => {
    if (!(id in errores)) return "";
    if (errores[id]) return "is-invalid";
    return String(valores[id] ?? "").trim() !== "" ? "is-valid" : "";
  };

  /* Props listas para un <input>, <select> (base "form-select") o <textarea> */
  const campo = (id, base = "form-control") => ({
    id,
    value: valores[id] ?? "",
    onChange: alCambiar,
    onBlur: alSalir,
    className: `${base} ${clase(id)}`.trim(),
    "aria-invalid": errores[id] ? "true" as const : "false" as const
  });

  /* Envío: valida todo; si hay errores muestra el resumen y enfoca el primero */
  const enviar = alEnviar => e => {
    e.preventDefault();
    const form = e.currentTarget;
    const nuevos = {};
    Object.keys(reglas).forEach(id => (nuevos[id] = calcular(id, valores)));
    setErrores(prev => ({ ...prev, ...nuevos }));
    const ok = Object.values(nuevos).every(m => !m);
    if (!ok) {
      setResumen("Revisa los campos marcados en rojo antes de continuar.");
      setTimeout(() => form.querySelector(".is-invalid")?.focus());
      return;
    }
    setResumen("");
    alEnviar(valores, form);
  };

  const reiniciar = (vals = inicial) => {
    setValores(vals);
    setErrores({});
    setResumen("");
  };

  return { valores, setValores, cambiarValor, errores, setErrores, resumen, setResumen, campo, clase, validarCampo, enviar, reiniciar };
}
