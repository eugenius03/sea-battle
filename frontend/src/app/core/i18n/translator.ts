import { Dictionary, en, PluralForms } from './en';
import { uk } from './uk';

export type Language = 'en' | 'uk';

export const DICTIONARIES: Record<Language, Dictionary> = { en, uk };

export interface Translator {
  readonly language: Language;
  readonly t: Dictionary;
  format(template: string, params: Record<string, string | number>): string;
  plural(forms: PluralForms, count: number, params?: Record<string, string | number>): string;
}

export function createTranslator(language: Language): Translator {
  const rules = new Intl.PluralRules(language);
  const format: Translator['format'] = (template, params) =>
    template.replace(/\{(\w+)\}/g, (match, key) => (key in params ? String(params[key]) : match));

  return {
    language,
    t: DICTIONARIES[language],
    format,
    plural(forms, count, params = {}) {
      const form = forms[rules.select(count) as keyof PluralForms] ?? forms.other;
      return format(form, { count, ...params });
    },
  };
}
