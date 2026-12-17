import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthState } from '@core/state/auth.state';
import { ToastService } from '@shared/components/toast/toast.service';
import { ButtonComponent } from '@shared/components/button/button.component';
import {
  SegmentedControlComponent,
  SegmentOption,
} from '@shared/components/segmented-control/segmented-control.component';
import { IconComponent } from '@shared/components/icon/icon.component';
import { UserRegistrationRequest } from '@core/models/auth.model';
import { safeReturnUrl } from '@core/utils/return-url.util';
import { I18nService } from '@core/i18n/i18n.service';
import { generateGuestNickname } from '@shared/utils/guest-nickname.util';
import {
  MAX_PASSWORD_LENGTH,
  MIN_PASSWORD_LENGTH,
  passwordProblem,
} from '@shared/utils/password.util';

type AuthMode = 'login' | 'register';

@Component({
  selector: 'app-auth',
  standalone: true,
  imports: [FormsModule, RouterLink, ButtonComponent, SegmentedControlComponent, IconComponent],
  templateUrl: './auth.component.html',
})
export class AuthComponent implements OnInit {
  private readonly authState = inject(AuthState);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly toast = inject(ToastService);
  private readonly i18n = inject(I18nService);

  readonly t = this.i18n.t;

  readonly mode = signal<AuthMode>('login');
  readonly loading = signal<boolean>(false);
  readonly guestLoading = signal<boolean>(false);
  readonly shaking = signal<'form' | 'guest' | null>(null);

  username = '';
  password = '';
  email = '';
  guestNickname = '';

  private returnUrl(): string {
    return safeReturnUrl(this.route.snapshot.queryParamMap.get('returnUrl'));
  }

  get isEmailInvalid(): boolean {
    const trimmed = this.email.trim();
    if (!trimmed) {
      return false;
    }
    return !/^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/.test(trimmed);
  }

  get passwordError(): string | null {
    const password = this.password.trim();
    if (this.mode() !== 'register' || !password) {
      return null;
    }
    const problem = passwordProblem(password);
    return problem
      ? this.i18n.format(this.t().reset[problem], {
          min: MIN_PASSWORD_LENGTH,
          max: MAX_PASSWORD_LENGTH,
        })
      : null;
  }

  readonly modeOptions = computed<SegmentOption<AuthMode>[]>(() => [
    { value: 'login', label: this.t().auth.signIn },
    { value: 'register', label: this.t().auth.register },
  ]);

  ngOnInit(): void {
    this.guestNickname = generateGuestNickname();
  }

  onModeChange(newMode: AuthMode): void {
    this.mode.set(newMode);
  }

  rerollGuestNickname(): void {
    this.guestNickname = generateGuestNickname();
  }

  suggestRegisterUsername(): void {
    this.username = generateGuestNickname();
  }

  onGuestSubmit(): void {
    const nick = this.guestNickname.trim();
    if (!nick) {
      this.toast.error(this.t().auth.enterNickname);
      return;
    }

    this.guestLoading.set(true);
    this.authState.guestLogin(nick).subscribe({
      next: (user) => {
        this.guestLoading.set(false);
        if (user) {
          this.toast.success(this.i18n.format(this.t().auth.welcomeGuest, { name: user.username }));
          this.router.navigateByUrl(this.returnUrl());
        } else {
          this.shaking.set('guest');
          this.toast.error(this.t().auth.guestSessionFailed);
        }
      },
      error: (err) => {
        this.guestLoading.set(false);
        this.shaking.set('guest');
        this.toast.error(err?.error?.message || this.t().auth.guestFailed);
      },
    });
  }

  onSubmit(): void {
    if (!this.username.trim() || !this.password.trim()) {
      this.toast.error(this.t().auth.needCredentials);
      return;
    }

    if (this.mode() === 'register' && this.isEmailInvalid) {
      this.toast.error(this.t().auth.invalidEmailToast);
      return;
    }

    if (this.passwordError) {
      this.toast.error(this.passwordError);
      return;
    }

    this.loading.set(true);

    if (this.mode() === 'login') {
      const credentials = { username: this.username.trim(), password: this.password.trim() };
      this.authState.login(credentials).subscribe({
        next: () => {
          this.loading.set(false);
          this.toast.success(this.t().auth.welcomeBack);
          this.router.navigateByUrl(this.returnUrl());
        },
        error: (err) => {
          this.loading.set(false);
          this.shaking.set('form');
          this.toast.error(err.error?.message || this.t().auth.loginFailed);
        },
      });
    } else {
      const registerPayload: UserRegistrationRequest = {
        username: this.username.trim(),
        password: this.password.trim(),
      };
      const trimmedEmail = this.email.trim();
      if (trimmedEmail) {
        registerPayload.email = trimmedEmail;
      }

      this.authState.register(registerPayload).subscribe({
        next: () => {
          this.loading.set(false);
          this.toast.success(this.t().auth.registered);
          this.router.navigateByUrl(this.returnUrl());
        },
        error: (err) => {
          this.loading.set(false);
          this.shaking.set('form');
          this.toast.error(err.error?.message || this.t().auth.registerFailed);
        },
      });
    }
  }
}
