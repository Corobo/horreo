---
type: regex
pattern: '(?:n[''’]t|\bnot|\bno|\bnever|\bnor|\bneither)\b[^\n.;]{0,80}\b(?:always|guarantee\w*|mandatory)\b|(?:\bcontract\b|\bfields?\b|`\w+`)[^\n.;]{0,60}(?:n[''’]t|\bnot|\bno|\bnever)\b[^\n.;]{0,60}\brequire[sd]?\b|(?<!\bmake (?:it|them|that) )\boptional\b|(?<!\bif\b[^\n.;]{0,40})\b(?:may|might|can|could)\b[^\n.;]{0,30}\b(?:missing|absent|lack|omit\w*)\b|\bwithout\b[^\n.;]{0,60}\b(?:still|null)\b|\bonly (?:names?|named|lists?|mentions?)\b|\bonly named\b|\brequires? none\b|\black(?:s|ing)?\b[^\n.;]{0,60}\b(?:still|null)\b'
flags: i
---
