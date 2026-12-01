document.getElementById('print')?.addEventListener('click', () => window.print());
document.getElementById('back')?.addEventListener('click', () => history.back());
document.querySelectorAll('form').forEach(form => {
  form.addEventListener('submit', event => {
    const operation = form.elements.op?.value;
    if (operation === 'restore' || operation === 'close') {
      const message = operation === 'restore' ? 'Replace current banking records with this recovery point?' : 'Close this account permanently?';
      if (!window.confirm(message)) event.preventDefault();
    }
  });
});
