import { computed, effect, Injectable, signal } from '@angular/core';
import { PluralForms } from './en';
import { createTranslator, Language } from './translator';

export type { Language };

const STORAGE_KEY = 'language';

function initialLanguage(): Language {
  try {
    const saved = localStorage.getItem(STORAGE_KEY);
    if (saved === 'en' || saved === 'uk') return saved;
  } catch {}
  const preferred = navigator.languages?.length ? navigator.languages : [navigator.language];
  const primary = preferred[0]?.toLowerCase() ?? '';
  return primary.startsWith('uk') || primary.startsWith('ru') ? 'uk' : 'en';
}

@Injectable({ providedIn: 'root' })
export class I18nService {
  readonly language = signal<Language>(initialLanguage());
  readonly translator = computed(() => createTranslator(this.language()));
  readonly t = computed(() => this.translator().t);

  constructor() {
    effect(() => {
      document.documentElement.lang = this.language();
    });
  }

  setLanguage(language: Language): void {
    this.language.set(language);
    try {
      localStorage.setItem(STORAGE_KEY, language);
    } catch {}
  }

  plural(forms: PluralForms, count: number): string {
    return this.translator().plural(forms, count);
  }

  format(template: string, params: Record<string, string | number>): string {
    return this.translator().format(template, params);
  }
}
