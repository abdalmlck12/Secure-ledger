export function validateOnBlurThenOnInput(state: { errors: string[] }) {
  return { validateOnModelUpdate: state.errors.length > 0 }
}
