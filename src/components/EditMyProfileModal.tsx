import React, { useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Eye,
  EyeOff,
  KeyRound,
  Phone,
  Save,
  User,
  X,
} from 'lucide-react';
import type { YouthUser } from '../types';

interface EditMyProfileModalProps {
  user: YouthUser;
  onSave: (
    fullName: string,
    phone: string,
    currentPin: string,
    newPin: string
  ) => Promise<{ ok: boolean; message: string }>;
  onClose: () => void;
}

export const EditMyProfileModal: React.FC<EditMyProfileModalProps> = ({
  user,
  onSave,
  onClose,
}) => {
  const [fullName, setFullName] = useState(user.fullName);
  const [phone, setPhone] = useState(user.phone);
  const [changePin, setChangePin] = useState(false);
  const [currentPin, setCurrentPin] = useState('');
  const [newPin, setNewPin] = useState('');
  const [confirmNewPin, setConfirmNewPin] = useState('');
  const [showPins, setShowPins] = useState(false);
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const normalizeDigits = (val: string) => val.replace(/\D/g, '').slice(0, 4);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (saving) return;
    setErrorMsg(null);

    const cleanName = fullName.trim();
    const cleanPhone = phone.trim();

    if (cleanName.length < 3) {
      setErrorMsg('الاسم بالكامل يجب أن يكون 3 أحرف على الأقل.');
      return;
    }
    if (cleanName.length > 80) {
      setErrorMsg('الاسم طويل جداً (الحد الأقصى 80 حرفاً).');
      return;
    }
    if (cleanPhone.length > 0) {
      const digitsOnly = cleanPhone.replace(/\D/g, '');
      if (digitsOnly.length < 7 || cleanPhone.length > 20) {
        setErrorMsg('يرجى إدخال رقم هاتف صحيح أو ترك الحقل فارغاً.');
        return;
      }
    }

    const wantsPinChange =
      changePin ||
      currentPin.trim().length > 0 ||
      newPin.trim().length > 0 ||
      confirmNewPin.trim().length > 0;

    if (wantsPinChange) {
      if (!/^\d{4}$/.test(currentPin.trim())) {
        setErrorMsg('يرجى إدخال الرقم السري الحالي (4 أرقام) لتأكيد التغيير.');
        return;
      }
      if (!/^\d{4}$/.test(newPin.trim())) {
        setErrorMsg('الرقم السري الجديد يجب أن يتكون من 4 أرقام فقط.');
        return;
      }
      if (newPin.trim() !== confirmNewPin.trim()) {
        setErrorMsg('تأكيد الرقم السري الجديد غير مطابق.');
        return;
      }
      if (newPin.trim() === currentPin.trim()) {
        setErrorMsg('الرقم السري الجديد يجب أن يختلف عن الرقم السري الحالي.');
        return;
      }
    }

    setSaving(true);
    const result = await onSave(
      cleanName,
      cleanPhone,
      wantsPinChange ? currentPin.trim() : '',
      wantsPinChange ? newPin.trim() : ''
    );
    setSaving(false);

    if (result.ok) {
      onClose();
    } else {
      setErrorMsg(result.message);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4"
      onClick={onClose}
    >
      <div
        className="max-h-[90dvh] w-full max-w-[460px] overflow-y-auto rounded-[24px] border border-gold-warm/50 bg-white p-5 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-start justify-between gap-2 border-b border-parchment-border pb-3">
          <div className="flex items-center gap-2.5">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-midnight text-gold-bright">
              <User className="h-5 w-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-midnight">تعديل بيانات حسابي</h3>
              <p className="text-[11px] text-ink-muted">
                يمكنك تحديث اسمك، رقم هاتفك، أو تغيير الرقم السري (PIN) الخاص بك
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="إغلاق"
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="mt-4 space-y-3.5">
          {errorMsg && (
            <div
              role="alert"
              className="flex items-start gap-2 rounded-xl border border-burgundy/35 bg-burgundy/10 px-3 py-2.5 text-xs font-bold text-burgundy"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{errorMsg}</span>
            </div>
          )}

          {/* Full Name */}
          <div className="space-y-1">
            <label
              htmlFor="edit_profile_name"
              className="flex items-center gap-1.5 text-xs font-bold text-midnight"
            >
              <User className="h-3.5 w-3.5 text-gold-warm" />
              <span>الاسم بالكامل</span>
            </label>
            <input
              id="edit_profile_name"
              type="text"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              maxLength={80}
              placeholder="اكتب اسمك الثلاثي..."
              data-testid="edit_profile_name_input"
              className="h-11 w-full rounded-xl border border-parchment-outline bg-white px-3.5 text-sm font-semibold text-ink-deep outline-none transition focus:border-midnight"
            />
          </div>

          {/* Phone */}
          <div className="space-y-1">
            <label
              htmlFor="edit_profile_phone"
              className="flex items-center gap-1.5 text-xs font-bold text-midnight"
            >
              <Phone className="h-3.5 w-3.5 text-gold-warm" />
              <span>رقم الهاتف (واتساب)</span>
            </label>
            <input
              id="edit_profile_phone"
              type="tel"
              dir="ltr"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              maxLength={20}
              placeholder="+971 5X XXX XXXX"
              data-testid="edit_profile_phone_input"
              className="h-11 w-full rounded-xl border border-parchment-outline bg-white px-3.5 text-left text-sm font-semibold text-ink-deep outline-none transition focus:border-midnight"
            />
          </div>

          {/* PIN Change Toggle Section */}
          <div className="overflow-hidden rounded-2xl border border-parchment-border bg-parchment/35">
            <label className="flex cursor-pointer items-center justify-between gap-2 px-3.5 py-3">
              <div className="flex items-center gap-2">
                <KeyRound className="h-4 w-4 text-midnight" />
                <div>
                  <p className="text-xs font-extrabold text-midnight">تغيير الرقم السري (PIN)</p>
                  <p className="text-[10.5px] text-ink-muted">
                    اتركه مغلقاً إذا كنت تريد تعديل الاسم أو الهاتف فقط
                  </p>
                </div>
              </div>
              <input
                type="checkbox"
                checked={changePin}
                onChange={(e) => {
                  const next = e.target.checked;
                  setChangePin(next);
                  if (!next) {
                    setCurrentPin('');
                    setNewPin('');
                    setConfirmNewPin('');
                  }
                }}
                data-testid="edit_profile_change_pin_toggle"
                className="h-4 w-4 accent-[#13313D]"
              />
            </label>

            {changePin && (
              <div className="space-y-2.5 border-t border-parchment-border bg-white p-3.5">
                <div className="flex items-center justify-between">
                  <span className="text-[11px] font-bold text-ink-muted">
                    يتكون الرقم السري من 4 أرقام فقط
                  </span>
                  <button
                    type="button"
                    onClick={() => setShowPins((v) => !v)}
                    className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-bold text-midnight hover:bg-parchment"
                  >
                    {showPins ? <EyeOff className="h-3.5 w-3.5" /> : <Eye className="h-3.5 w-3.5" />}
                    <span>{showPins ? 'إخفاء' : 'إظهار'}</span>
                  </button>
                </div>

                <div className="space-y-1">
                  <label className="text-[11px] font-bold text-midnight">
                    الرقم السري الحالي (4 أرقام)
                  </label>
                  <input
                    type={showPins ? 'text' : 'password'}
                    inputMode="numeric"
                    maxLength={4}
                    dir="ltr"
                    value={currentPin}
                    onChange={(e) => setCurrentPin(normalizeDigits(e.target.value))}
                    placeholder="••••"
                    data-testid="edit_profile_current_pin_input"
                    className="h-10 w-full rounded-xl border border-parchment-outline px-3 text-center text-base font-extrabold tracking-[0.45em] text-ink-deep outline-none focus:border-midnight"
                  />
                </div>

                <div className="grid grid-cols-2 gap-2">
                  <div className="space-y-1">
                    <label className="text-[11px] font-bold text-midnight">
                      الرقم السري الجديد
                    </label>
                    <input
                      type={showPins ? 'text' : 'password'}
                      inputMode="numeric"
                      maxLength={4}
                      dir="ltr"
                      value={newPin}
                      onChange={(e) => setNewPin(normalizeDigits(e.target.value))}
                      placeholder="••••"
                      data-testid="edit_profile_new_pin_input"
                      className="h-10 w-full rounded-xl border border-parchment-outline px-3 text-center text-base font-extrabold tracking-[0.45em] text-ink-deep outline-none focus:border-midnight"
                    />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[11px] font-bold text-midnight">
                      تأكيد الرقم الجديد
                    </label>
                    <input
                      type={showPins ? 'text' : 'password'}
                      inputMode="numeric"
                      maxLength={4}
                      dir="ltr"
                      value={confirmNewPin}
                      onChange={(e) => setConfirmNewPin(normalizeDigits(e.target.value))}
                      placeholder="••••"
                      data-testid="edit_profile_confirm_pin_input"
                      className="h-10 w-full rounded-xl border border-parchment-outline px-3 text-center text-base font-extrabold tracking-[0.45em] text-ink-deep outline-none focus:border-midnight"
                    />
                  </div>
                </div>
              </div>
            )}
          </div>

          <div className="flex items-start gap-2 rounded-xl bg-status-approvedBg/70 px-3 py-2 text-[11px] text-ink-muted">
            <CheckCircle2 className="mt-0.5 h-3.5 w-3.5 shrink-0 text-status-approved" />
            <span>
              تعديل بياناتك لا يؤثر على نقاطك أو مهامك السابقة؛ ويُحفظ فوراً لحسابك فقط.
            </span>
          </div>

          {/* Actions */}
          <div className="flex items-center gap-2 pt-1">
            <button
              type="submit"
              disabled={saving}
              data-testid="edit_profile_save_button"
              className="flex h-12 flex-1 items-center justify-center gap-2 rounded-2xl bg-midnight text-sm font-bold text-white shadow transition hover:bg-midnight-dark active:scale-[0.99] disabled:opacity-50"
            >
              <Save className="h-4 w-4 text-gold-bright" />
              <span>{saving ? 'جاري حفظ التعديلات...' : 'حفظ التعديلات'}</span>
            </button>
            <button
              type="button"
              onClick={onClose}
              disabled={saving}
              className="flex h-12 items-center justify-center rounded-2xl border border-parchment-outline px-4 text-xs font-bold text-ink-muted transition hover:bg-parchment"
            >
              إلغاء
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
