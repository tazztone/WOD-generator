import { useState, useMemo } from 'react';
import { ArrowLeft, Calculator, AlertCircle, HelpCircle } from 'lucide-react';
import { LOCALES } from '../data/locales';
import { calculateOneRepMax, calculatePercentages } from '../engine/calculator';
import { Card } from '../components/ui/Card';

export const OneRepMaxScreen = ({ lang, unit, onBack, onTooltip }) => {
  const t = LOCALES[lang];
  const [weight, setWeight] = useState('');
  const [reps, setReps] = useState('');

  const oneRepMax = useMemo(() => {
    const w = parseFloat(weight);
    const r = parseFloat(reps);
    if (isNaN(w) || isNaN(r)) return 0;
    return calculateOneRepMax(w, r);
  }, [weight, reps]);

  const percentages = useMemo(() => calculatePercentages(oneRepMax), [oneRepMax]);

  return (
    <div className="flex flex-col h-full bg-slate-900 px-5 pt-3 pb-5 overflow-y-auto animate-fade-in duration-500">
      <div className="flex items-center justify-between mb-6">
        <div className="flex items-center gap-4">
          <button onClick={onBack} className="text-slate-400 hover:text-white">
            <ArrowLeft size={24} />
          </button>
          <h2 className="text-xl font-black text-white italic flex items-center gap-2">
            <Calculator size={24} className="text-emerald-400" />
            {t.calculator}
          </h2>
        </div>
        {onTooltip && (
          <button
            type="button"
            onClick={(e) => onTooltip(e, t.tt?.calculator)}
            className="text-slate-500 hover:text-slate-300 transition-colors p-1"
            aria-label="Formula info"
          >
            <HelpCircle size={20} />
          </button>
        )}
      </div>

      <div className="space-y-6">
        <div className="grid grid-cols-2 gap-4">
          <Card className="flex flex-col gap-2">
            <span className="text-xs font-bold text-slate-400 uppercase">
              {t.weight} ({unit})
            </span>
            <input
              type="number"
              value={weight}
              onChange={(e) => setWeight(e.target.value)}
              className="bg-transparent text-2xl font-black text-emerald-400 focus:outline-none w-full placeholder-slate-700"
              placeholder="0"
              aria-label={t.weight}
            />
          </Card>
          <Card className="flex flex-col gap-2">
            <span className="text-xs font-bold text-slate-400 uppercase">{t.reps}</span>
            <input
              type="number"
              value={reps}
              onChange={(e) => setReps(e.target.value)}
              className="bg-transparent text-2xl font-black text-emerald-400 focus:outline-none w-full placeholder-slate-700"
              placeholder="0"
              aria-label={t.reps}
            />
          </Card>
        </div>

        {oneRepMax > 0 && (
          <div className="space-y-6 animate-zoom-in duration-300 pb-10">
            <Card className="bg-emerald-500/10 border-emerald-500/30 text-center py-6">
              <span className="text-sm font-bold text-emerald-400 uppercase tracking-widest inline-flex items-center justify-center gap-1.5 mb-1">
                {t.estimated1RM}
                {onTooltip && (
                  <button
                    type="button"
                    onClick={(e) => onTooltip(e, t.tt?.calculator)}
                    className="text-emerald-400/60 hover:text-emerald-300 transition-colors"
                    aria-label="Formula info"
                  >
                    <HelpCircle size={14} />
                  </button>
                )}
              </span>
              <span className="text-5xl font-black text-white">{oneRepMax}</span>
              <span className="text-lg font-bold text-emerald-400/70 ml-1">{unit}</span>
              {parseFloat(reps) > 10 && (
                <div className="mt-3 mx-4 flex items-center justify-center gap-1.5 text-xs text-amber-400 bg-amber-500/10 border border-amber-500/20 rounded-md py-1.5 px-2.5">
                  <AlertCircle size={14} className="shrink-0" />
                  <span>{t.highRepsWarning}</span>
                </div>
              )}
            </Card>

            <div>
              <h3 className="text-sm font-bold text-slate-400 uppercase mb-3">{t.percentages}</h3>
              <div className="grid grid-cols-3 gap-2">
                {percentages.map(({ percentage, value, reps }) => {
                  const repLabel =
                    reps === 1 ? t.rep || 'Rep' : t.repsUnit || t.repsShort || t.reps || 'Reps';
                  return (
                    <div
                      key={percentage}
                      className="bg-slate-800 p-3 rounded-lg border border-slate-700 text-center flex flex-col justify-center items-center"
                    >
                      <div className="text-xs text-slate-500 font-bold">{percentage}%</div>
                      <div className="text-lg font-bold text-white leading-tight my-0.5">
                        {value} <span className="text-xs text-slate-500">{unit}</span>
                      </div>
                      <div className="text-xs font-semibold text-emerald-400">
                        {reps} {repLabel}
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
