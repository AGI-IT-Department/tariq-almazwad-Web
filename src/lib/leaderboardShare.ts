import type { LeaderboardEntry } from '../types';

export const LEADERBOARD_SHARE_LIMIT = 50;

function formatNowArabicEgypt(): string {
  try {
    const now = new Date();
    const datePart = new Intl.DateTimeFormat('ar-EG', {
      day: 'numeric',
      month: 'long',
      year: 'numeric',
    }).format(now);
    const timePart = new Intl.DateTimeFormat('ar-EG', {
      hour: 'numeric',
      minute: '2-digit',
      hour12: true,
    }).format(now);
    return `${datePart} • الساعة ${timePart}`;
  } catch {
    return new Date().toLocaleString('ar-EG');
  }
}

function rankBadge(rank: number): string {
  if (rank === 1) return '🥇';
  if (rank === 2) return '🥈';
  if (rank === 3) return '🥉';
  if (rank <= 10) return '⭐';
  return '▫️';
}

/**
 * Builds an exciting, WhatsApp-ready Arabic Top-50 leaderboard share message
 * strictly WITHOUT showing any scores/points — only ranks 1..50 and names.
 */
export function buildTop50LeaderboardShareMessage(
  entries: LeaderboardEntry[],
  limit = LEADERBOARD_SHARE_LIMIT
): string {
  const topEntries = entries.slice(0, limit);
  const stamp = formatNowArabicEgypt();

  const lines: string[] = [
    '🔥🏆 *تحديث أبطال تحدي طريق المذود (أفضل 50 مركز)* 🏆🔥',
    '✨ *اجتماع أبو سيفين للشباب الخريجين* ✨',
    `📅 لقطة لحظية: ${stamp}`,
    '',
    '⚡ *خليكم مستعدين ومصحصحين!*',
    'الترتيب مولّع 🔥 وبيتغيّر *كذا مرة في اليوم الواحد* مع كل مهمة يومية أو أسبوعية بتتعتمد!',
    '🎯 الدرجات سرّية والمنافسة مفتوحة للجميع — كل مهمة بتعملها النهاردة ممكن ترفعك كذا مركز لفوق! 💪✨',
    '',
  ];

  if (topEntries.length === 0) {
    lines.push('لا يوجد مشاركون في القائمة بعد — كن أول بطل يبدأ اليوم! 🌟');
  } else {
    lines.push(`🏅 *ترتيب المراكز (1 — ${topEntries.length}) بدون درجات:*`);
    lines.push('━━━━━━━━━━━━━━━');
    topEntries.forEach((entry) => {
      const badge = rankBadge(entry.rank);
      const tieTag = entry.isTied ? ' (مكرر)' : '';
      const name = entry.user.fullName.trim();
      if (entry.rank <= 3) {
        lines.push(`${badge} *المركز ${entry.rank}${tieTag}: ${name}*`);
      } else {
        lines.push(`${badge} ${entry.rank}.${tieTag} ${name}`);
      }
    });
    lines.push('━━━━━━━━━━━━━━━');
  }

  lines.push(
    '',
    '🚀 *يلا يا أبطال — محدش يقف!*',
    'اللي جوه الـ 50 يحافظ على مكانه ويطلع للقمة، واللي لسه برّه الفرصة قدامه كبيرة جداً ومفيش حاجة مستحيلة! 🙌🔥',
    'شدّوا حيلكم، كمّلوا مهامكم اليومية والأسبوعية، واجمعوا نقاط أكتر — التحديث الجاي ممكن يكون اسمك فوق! 🌟',
    '',
    '📖 *«كُلُّ شَيْءٍ أَسْتَطِيعُهُ فِي الْمَسِيحِ الَّذِي يُقَوِّينِي»*'
  );

  return lines.join('\n');
}
