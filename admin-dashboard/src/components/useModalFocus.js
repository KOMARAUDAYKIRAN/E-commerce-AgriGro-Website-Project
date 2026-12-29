import {useEffect, useRef} from 'react';

export function useModalFocus(onClose, busy) {
  const dialog = useRef(null);
  useEffect(() => {
    const previous = document.activeElement;
    const first = dialog.current?.querySelector('input,textarea,select');
    first?.focus();
    return () => { if (previous instanceof HTMLElement && document.contains(previous)) previous.focus(); };
  }, []);
  function onKeyDown(event) {
    if (event.key === 'Escape' && !busy) { event.preventDefault(); onClose(); return; }
    if (event.key !== 'Tab') return;
    const controls = [...dialog.current.querySelectorAll('button:not(:disabled),input:not(:disabled),textarea:not(:disabled),select:not(:disabled),a[href]')];
    if (!controls.length) return;
    const first = controls[0], last = controls[controls.length-1];
    if (event.shiftKey && document.activeElement === first) {event.preventDefault();last.focus();}
    else if (!event.shiftKey && document.activeElement === last) {event.preventDefault();first.focus();}
  }
  return {dialog,onKeyDown};
}
