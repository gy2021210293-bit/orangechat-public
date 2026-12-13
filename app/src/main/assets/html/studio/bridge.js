(() => {
  const pending = new Map();
  let sequence = 0;
  window.resolveStudio = (id, response) => {
    const callback = pending.get(id);
    if (!callback) return;
    pending.delete(id);
    const { value, error } = JSON.parse(response);
    if (error) callback.reject(new Error(error));
    else callback.resolve(value);
  };
  window.studio = (method, args = {}) => new Promise((resolve, reject) => {
    const id = ++sequence;
    pending.set(id, { resolve, reject });
    OrangeStudio.invoke(method, JSON.stringify(args), id);
  });
})();
