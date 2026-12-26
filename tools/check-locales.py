"""Validate bundled UI translations without Android or network access."""
from pathlib import Path
import json,re,xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]/'app/src/main'
catalogues=root/'assets/i18n';english=json.loads((catalogues/'en.json').read_text(encoding='utf-8'));tags=json.loads((catalogues/'languages.json').read_text(encoding='utf-8'))
assert tags[0]=='en-GB' and len(tags)==len(set(tags))
placeholders=lambda text:sorted(re.findall(r'\{[0-9]+\}',text))
# What automatic translation gives back when it is lost: one word, again and again.
noise=re.compile(r'(?i)(?<!\w)(\w{2,})(?:\W+\1(?!\w)){2,}')
for tag in tags:
    assert re.fullmatch(r'[a-z]{2,3}(?:-[A-Za-z0-9]{2,8})*',tag),tag
    if tag=='en-GB':continue
    table=json.loads((catalogues/f'{tag}.json').read_text(encoding='utf-8'))
    for source,target in table.items():
        assert source in english,(tag,source)
        assert placeholders(source)==placeholders(target),(tag,source,'unsafe placeholders')
        assert target.strip(),(tag,source,'empty translation')
        assert not noise.search(target) or noise.search(source),(tag,source,'the same word over and over')
        assert re.search(r'\w',target) or not re.search(r'\w',source),(tag,source,'no words')
        for marker in ('▁','⁇','<unk>'):
            assert marker in source or marker not in target,(tag,source,'leaked translation tokens')
# A phrase with gaps is matched in order, so an earlier, looser one must not take a later one's text.
gap=re.compile(r'\{[0-9]+\}')
templates=[(re.compile('^'+'(.+?)'.join(map(re.escape,gap.split(k)))+'$'),k) for k in english if gap.search(k)]
for _,phrase in templates:
    sample=gap.sub('7',phrase)
    first=next(k for pattern,k in templates if pattern.match(sample))
    assert first==phrase,(phrase,'would be translated as',first,'so put it earlier in every catalogue')

# Words on screen that no catalogue knows would show in English for everyone, so look for them in the code.
word=r'"((?:[^"\\]|\\.)*)"'
calls=r'Text|Icon|Toggle|Link|SwitchRow|PanelHeader|SectionHeader|EmptyState|ActionChip|QueueChip|group|Choice|Slider\\w*|toast|translate|Findable|PlaylistEntry|CircleAction|OverlayPill|Chips?|Pick\\w*|Action\\w*|AppLanguage\\.text'
places=[re.compile(p) for p in (
    r'\bText\(\s*(?:if \([^"\n]*\) )?'+word+r'(?:\s*else\s*'+word+')?',
    r'\b(?:'+calls+r')\((?:[^"()\n]|\([^()\n]*\))*'+word+r'(?:,\s*'+word+r')?(?:,\s*'+word+')?',
    r'(?:else|->) "([A-Z][^"\\]*)"',
    r'(?:message|error|label|title|text) = "([A-Z][^"\\]*)"',
)]
# Names, and an animation's label that nobody sees.
same_everywhere={'SponsorBlock','DeArrow','CuttleTube','Done button shape'}
inserted=re.compile(r'\$\{(?:[^{}]|\{[^{}]*\})*\}|\$\w+')
def phrase_of(literal):
    numbers=iter(range(99))
    literal=literal.replace('\\"','"').replace("\\'","'").replace('\\n','\n').replace('\\u2019','’')
    return inserted.sub(lambda m:'{%d}'%next(numbers),literal)
missing={}
for file in sorted((root/'java').rglob('*.kt')):
    code=file.read_text(encoding='utf-8')
    for place in places:
        for found in place.finditer(code):
            if 'localise = false' in code[found.start():code.find('\n',found.end())]:continue
            for literal in filter(None,found.groups()):
                if '${' in inserted.sub('',literal):continue  # cut short by quotes inside the braces
                if not re.search('[A-Za-z]{2}',inserted.sub('',literal)):continue
                phrase=phrase_of(literal)
                if phrase not in english and phrase not in same_everywhere:
                    missing.setdefault(phrase,f"{file.name}:{code.count(chr(10),0,found.start())+1}")
assert not missing,'Not in en.json, so always shown in English:\n'+'\n'.join(f'  {where}: {phrase}' for phrase,where in missing.items())
config=ET.parse(root/'res/xml/locales_config.xml').getroot();ns='{http://schemas.android.com/apk/res/android}'
assert {n.attrib[ns+'name'] for n in config}==set(tags)
print(f'{len(tags)} language choices; {len(english)} UI phrases; all placeholders and locale declarations valid.')
