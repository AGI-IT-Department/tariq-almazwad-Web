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
 * Builds an exciting, WhatsApp-ready Arabic full leaderboard share message
 * showing ranks, names, and total approved points for all participants.
 */
export function buildTop50LeaderboardShareMessage(
  entries: LeaderboardEntry[],
  limit?: number
): string {
  const listedEntries = typeof limit === 'number' && limit > 0 ? entries.slice(0, limit) : entries;
  const stamp = formatNowArabicEgypt();

  const lines: string[] = [
    '🔥🏆 *تحديث أبطال تحدي طريق المذود (القائمة الكاملة)* 🏆🔥',
    '✨ *اجتماع أبو سيفين للشباب الخريجين* ✨',
    `📅 لقطة لحظية: ${stamp}`,
    '',
    '⚡ *خليكم مستعدين ومصحصحين!*',
    'الترتيب مولّع 🔥 وبيتغيّر *كذا مرة في اليوم الواحد* مع كل مهمة يومية أو أسبوعية بتتعتمد!',
    '🎯 المنافسة مشتعلة بين الكل — كل مهمة بتعملها النهاردة ممكن ترفعك كذا مركز لفوق وتقرّبك من القمة! 💪✨',
    '',
  ];

  if (listedEntries.length === 0) {
    lines.push('لا يوجد مشاركون في القائمة بعد — كن أول بطل يبدأ اليوم! 🌟');
  } else {
    lines.push(`🏅 *ترتيب جميع الأبطال (${listedEntries.length} بطل) بإجمالي النقاط:*`);
    lines.push('━━━━━━━━━━━━━━━');
    listedEntries.forEach((entry) => {
      const badge = rankBadge(entry.rank);
      const tieTag = entry.isTied ? ' (مكرر)' : '';
      const name = entry.user.fullName.trim();
      const pts = entry.totalApprovedPoints;
      if (entry.rank <= 3) {
        lines.push(`${badge} *المركز ${entry.rank}${tieTag}: ${name}* — *${pts} نقطة*`);
      } else {
        lines.push(`${badge} ${entry.rank}.${tieTag} ${name} — ${pts} نقطة`);
      }
    });
    lines.push('━━━━━━━━━━━━━━━');
  }

  lines.push(
    '',
    '🚀 *يلا يا أبطال — محدش يقف!*',
    'اللي في المقدمة يحافظ على مكانه ويطلع للقمة، واللي لسه تحت شوية الفرصة قدامه كبيرة جداً ومفيش حاجة مستحيلة! 🙌🔥',
    'شدّوا حيلكم، كمّلوا مهامكم اليومية والأسبوعية، واجمعوا نقاط أكتر — التحديث الجاي ممكن يكون اسمك فوق! 🌟',
    '',
    '📖 *«كُلُّ شَيْءٍ أَسْتَطِيعُهُ فِي الْمَسِيحِ الَّذِي يُقَوِّينِي»*'
  );

  return lines.join('\n');
}
