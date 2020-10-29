package cz.caver.renderer.glfx.parse;

import cz.caver.renderer.glsl.GLSLShader;
import java.io.IOException;

%%

%public
%class GLFXLexer
%implements GLFXTokens

%unicode
%line

%type int
%eofval{
return GLFXTokens.ENDINPUT;
%eofval}

%{

private StringBuilder glslCode = new StringBuilder();

private char openChar;
private char closeChar;
private int braceBalance;
private StringBuilder block = new StringBuilder();

private Element semantic;

public int getLine() {
    return yyline;
}

public Element getSemantic() {
    return semantic;
}

public String getGLSLCode() {
    return glslCode.toString();
}

public Element.Block readBlock(char openChar, char closeChar) throws IOException {
    this.openChar = openChar;
    this.closeChar = closeChar;
    braceBalance = 1;
    block.setLength(0);
    block.append("{");
    
    int firstLine = yyline;
    yybegin(GLSL);
    // Throw away BLOCK token
    yylex();
    yypushback(1);
    
    return new Element.Block(firstLine, block.toString());
}

private boolean readChar(int c) {
    block.append((char) c);
    if (c <= 0) {
        throw new RuntimeException("Brace balance error\n");
    } else if (c == openChar) {
        braceBalance++;
    } else if (c == closeChar) {
        braceBalance--;
        if (braceBalance < 0) {
            throw new RuntimeException("Brace balance error\n");   
        } else if (braceBalance == 0) {
            return true;
        }
    }
    return false;
}

public void reset() {
    //System.out.println("Reseting lexer");
    glslCode.setLength(0);
    yybegin(YYINITIAL);
}

private void errLex(String token) {
    throw new RuntimeException("0(" + yyline + ") : error: Unkown token \"" + token + "\"");
}

%}

IDENTIFIER = [a-zA-Z][a-zA-Z0-9_]*
INTEGER    = 0|([1-9][0-9]*)
DECIMAL    = [0-9]*((\.[0-9])|([0-9]\.))[0-9]*
INT        = -{INTEGER}|{INTEGER}
FLOAT      = -{DECIMAL}|{DECIMAL}
STRING     = \"[^\"\n]*\"
WHITESPACE = [\t\r\n ]
NEWLINE    = \r|\n|\r\n
COMMENT    = \/\/[^\n\\]*(\\+[^\\][^\n\\]*)*{NEWLINE}
MLC        = \/\*[^*]*\*(([^*/][^*]*)*\*)*\/

%state GLFX
%state GLSL

%%

<YYINITIAL> {

^"#include"[\t ]+{STRING}[\t ]*{NEWLINE}        {
                                                    String macro = yytext();
                                                    int first = macro.indexOf('"');
                                                    int last = macro.lastIndexOf('"');
                                                    String path = macro.substring(first + 1, last);
                                                    // lexer has already jumped one line, since \n was eaten
                                                    semantic = new Element.Include(yyline - 1, path);
                                                    return INCLUDE;
                                                }
"program"                                       { semantic = new ProgramElement(yyline, false); yybegin(GLFX); return PROGRAM; }
"stages"                                        { semantic = new ProgramElement(yyline, true); yybegin(GLFX); return PROGRAM; }
"shader"                                        { semantic = new ShaderElement(yyline); yybegin(GLFX); return SHADER; }
"interface"                                     { semantic = new InterfaceElement(yyline); yybegin(GLFX); return GLFXTokens.INTERFACE; }
/*"sampler"                                       { line = yyline; stringVal = yytext(); yybegin(GLFX); return SAMPLER; }*/
"technique"                                     { semantic = new TechniqueElement(yyline); yybegin(GLFX); return TECHNIQUE; }
{COMMENT}                                       { glslCode.append(yytext()); /* Single line comment (with possible continuation) */ }
{MLC}                                           { glslCode.append(yytext()); /* Multiline comment */ }
{WHITESPACE}+                                   { glslCode.append(yytext()); }
.                                               { glslCode.append(yytext()); }

}

<GLFX> {

"pass"                                          { semantic = new PassElement(yyline); return PASS; }
"loadResource"                                  { semantic = new Element.Resource(yyline); return RESOURCE; }
"centroid"                                      { semantic = new Element.StorageType(yyline, Element.StorageType.Type.CENTROID); return STORAGET; }
"patch"                                         { semantic = new Element.StorageType(yyline, Element.StorageType.Type.PATCH); return STORAGET; }
"vs"                                            { semantic = new ProgramElement.ShaderType(yyline, GLSLShader.Type.VERTEX); return SHADER_TYPE; }
"tc"                                            { semantic = new ProgramElement.ShaderType(yyline, GLSLShader.Type.TESS_CONTROL); return SHADER_TYPE; }
"te"                                            { semantic = new ProgramElement.ShaderType(yyline, GLSLShader.Type.TESS_EVALUATION); return SHADER_TYPE; }
"gs"                                            { semantic = new ProgramElement.ShaderType(yyline, GLSLShader.Type.GEOMETRY); return SHADER_TYPE; }
"fs"                                            { semantic = new ProgramElement.ShaderType(yyline, GLSLShader.Type.FRAGMENT); return SHADER_TYPE; }
"cs"                                            { semantic = new ProgramElement.ShaderType(yyline, GLSLShader.Type.COMPUTE); return SHADER_TYPE; }
{STRING}                                        {
                                                    String value = yytext();
                                                    semantic = new Element.Literal(yyline, value.substring(1, value.length() - 1));
                                                    return STRING;
                                                }
{INT}                                           { semantic = new Element.Literal(yyline, Integer.parseInt(yytext())); return INT; }
{FLOAT}                                         { semantic = new Element.Literal(yyline, Float.parseFloat(yytext())); return FLOAT; }
"in"                                            { semantic = new Element.StorageQualifier(yyline, Element.StorageQualifier.Type.IN); return STORAGEQ; }
"out"                                           { semantic = new Element.StorageQualifier(yyline, Element.StorageQualifier.Type.OUT); return STORAGEQ; }
/*"gl_FragDepth"                                  { line = yyline; stringVal = yytext(); return GL_FRAGDEPTH; }*/
"true"                                          { semantic = new Element.Literal(yyline, true); return BOOL; }
"false"                                         { semantic = new Element.Literal(yyline, false); return BOOL; }
{IDENTIFIER}                                    { semantic = new Element.Identifier(yyline, yytext()); return IDENTIFIER; }
"("                                             { return LP; }
")"                                             { return RP; }
"{"                                             { return LB; }
"}"                                             { return RB; }
"["[\t ]*"]"                                    { return EMPTY_ARRAY_BRACKETS; }
","                                             { return COMMA; }
"="                                             { return EQUALS; }
";"                                             { return SC; }
":"                                             { return COLON; }
{COMMENT}                                       { /* Single line comment (with possible continuation) */ }
{MLC}                                           { /* Multiline comment */ }
{WHITESPACE}+                                   { /* Ignore whitespace */ }
.                                               { errLex(yytext()); }

}

<GLSL> {

{WHITESPACE}                                    { if (readChar(zzInput)) { yybegin(GLFX); return BLOCK; } }
.                                               { if (readChar(zzInput)) { yybegin(GLFX); return BLOCK; } }

}