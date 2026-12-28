package app.orfeu.data

import org.json.JSONArray
import org.json.JSONObject

/*
 * Texto de um campo do JSON, vazio quando o campo falta ou vem null.
 *
 * No Android, optString de um campo null devolve o texto "null" (o org.json dos testes devolve ""):
 * uma cifra da API sem conteúdo virava a cifra "null", o UG mostrava "tom null" e o cantor podia
 * aparecer como "null". Use sempre estas funções no lugar de optString.
 */

fun JSONObject.campoTexto(nome: String): String = if (isNull(nome)) "" else optString(nome)

fun JSONArray.campoTexto(i: Int): String = if (isNull(i)) "" else optString(i)
