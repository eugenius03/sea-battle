export const MIN_PASSWORD_LENGTH = 6;
export const MAX_PASSWORD_LENGTH = 72;

export type PasswordProblem = 'tooShort' | 'tooLong' | 'characters';

export function passwordProblem(password: string): PasswordProblem | null {
  if (!/^[\x21-\x7E]*$/.test(password)) return 'characters';
  if (password.length < MIN_PASSWORD_LENGTH) return 'tooShort';
  if (password.length > MAX_PASSWORD_LENGTH) return 'tooLong';
  return null;
}
